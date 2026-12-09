package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Checks the database security rules with direct REST requests, sent either with no
 * authentication or with a real emulator ID token, so none of the app's own validation is
 * involved.
 *
 * <p>Runs only in the {@code emulator} build variant against the local emulators with
 * {@code database.rules.json} loaded. Every account and record uses random IDs and is deleted
 * afterwards. Staff, manager, and existing customer records are seeded with emulator
 * administrator access, as the shop owner would do in the Firebase Console.</p>
 */
@RunWith(AndroidJUnit4.class)
public class RulesRestEmulatorTest {

    private static final String LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK";

    private final List<String> createdPaths = new ArrayList<>();
    private final List<String> createdUids = new ArrayList<>();
    private String menuItemId;
    /** The order ID used by the most recent {@link #placeOrder} call. */
    private String placeOrderId;

    /**
     * Skips the test unless this is the emulator build, then seeds one menu item.
     *
     * @throws Exception if seeding fails
     */
    @Before
    public void setUp() throws Exception {
        assumeTrue("Not the emulator build variant", FirebaseEnvironment.isLocalTestMode());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission(context.getPackageName(), LOCAL_NETWORK_PERMISSION);
        menuItemId = "rest-latte-" + random();
        seed(FirebaseNodes.MENU_ITEMS + "/" + menuItemId,
                "{\"name\":\"Latte\",\"category\":\"Hot\",\"description\":\"Test\","
                        + "\"basePrice\":4.5,\"isAvailable\":true,\"isCustomizable\":true}");
    }

    /**
     * Deletes every record and account this test created, even if it failed.
     *
     * @throws Exception if cleanup fails
     */
    @After
    public void cleanUp() throws Exception {
        for (String path : createdPaths) {
            EmulatorAdmin.delete(path);
        }
        for (String uid : createdUids) {
            EmulatorAdmin.delete(FirebaseNodes.USERS + "/" + uid);
            EmulatorAdmin.deleteAccount(uid);
        }
    }

    @Test
    public void unauthenticatedRequests_areDenied() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        String profile = FirebaseNodes.USERS + "/" + customer.uid;
        assertDenied(EmulatorAdmin.requestAs("GET", profile, null, null, null));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS, null, null, null));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.MENU_ITEMS, null, null, null));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.ORDERS, null, null, null));
        assertDenied(EmulatorAdmin.requestAs("PUT", FirebaseNodes.USERS + "/someone", null,
                "{\"userID\":\"someone\"}", null));
        assertDenied(EmulatorAdmin.requestAs("DELETE", profile, null, null, null));
    }

    @Test
    public void selfRegistration_onlyCreatesOwnCustomerProfileWithZeroPoints() throws Exception {
        EmulatorAdmin.TestUser user = newAccount();
        EmulatorAdmin.TestUser other = newAccount();
        String path = FirebaseNodes.USERS + "/" + user.uid;
        String uid = JSONObject.quote(user.uid);
        String email = JSONObject.quote(user.email);
        String valid = "{\"userID\":" + uid + ",\"fullName\":\"Sam\",\"email\":" + email
                + ",\"role\":\"customer\",\"pointsBalance\":0}";

        assertDenied(put(path, valid.replace("\"customer\"", "\"staff\""), user));
        assertDenied(put(path, valid.replace("\"customer\"", "\"manager\""), user));
        assertDenied(put(path, valid.replace(":0}", ":10}"), user));
        assertDenied(put(path, valid.replace(":0}", ":0.5}"), user));
        assertDenied(put(path, valid.replace(":0}", ":\"0\"}"), user));
        assertDenied(put(path, valid.replace(email, JSONObject.quote(other.email)), user));
        assertDenied(put(path, valid.replace(uid, JSONObject.quote(other.uid)), user));
        assertDenied(put(path, valid.replace("\"Sam\"", "42"), user));
        assertDenied(put(path, valid.replace("\"Sam\"", "\"\""), user));
        assertDenied(put(path, valid.replace("}", ",\"password\":\"secret1\"}"), user));
        assertDenied(put(path, "{\"userID\":" + uid + ",\"email\":" + email
                + ",\"role\":\"customer\",\"pointsBalance\":0}", user));
        // Writing another user's record is denied even with valid content.
        assertDenied(put(FirebaseNodes.USERS + "/" + other.uid, valid, user));
        assertEquals("null", EmulatorAdmin.get(path).trim());

        assertAllowed(put(path, valid, user));
        assertAllowed(EmulatorAdmin.requestAs("GET", path, null, null, user));
    }

    @Test
    public void existingProfile_cannotBeOverwrittenDeletedOrEscalated() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(10);
        String path = FirebaseNodes.USERS + "/" + customer.uid;
        String original = EmulatorAdmin.get(path);

        String sameRecord = original;
        assertDenied(put(path, sameRecord, customer));
        assertDenied(EmulatorAdmin.requestAs("DELETE", path, null, null, customer));
        assertDenied(put(path + "/role", "\"manager\"", customer));
        assertDenied(put(path + "/fullName", "\"Someone Else\"", customer));
        assertDenied(put(path + "/email", JSONObject.quote("new@example.com"), customer));
        assertDenied(put(path + "/password", "\"secret1\"", customer));
        assertDenied(put(path + "/pointsBalance", "500", customer));
        assertDenied(put(path + "/pointsBalance", "9", customer));
        assertDenied(EmulatorAdmin.requestAs("DELETE", path + "/pointsBalance", null, null,
                customer));
        assertDenied(EmulatorAdmin.requestAs("PATCH", path, null,
                "{\"role\":\"staff\",\"pointsBalance\":100}", customer));

        assertEquals(new JSONObject(original).toString(),
                new JSONObject(EmulatorAdmin.get(path)).toString());
    }

    @Test
    public void profiles_arePrivateAndCannotBeListedOrQueried() throws Exception {
        EmulatorAdmin.TestUser first = newCustomer(0);
        EmulatorAdmin.TestUser second = newCustomer(0);
        EmulatorAdmin.TestUser manager = newStaff("manager");

        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS + "/" + first.uid,
                null, null, second));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS, null, null, first));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS,
                "orderBy=%22userID%22&equalTo=" + quoted(first.uid), null, first));
        // Staff and managers do not need to read customer profiles.
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS + "/" + first.uid,
                null, null, manager));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.USERS, null, null, manager));
    }

    @Test
    public void pointsBalance_cannotBeChangedByAStandaloneWrite() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(60);
        EmulatorAdmin.TestUser other = newCustomer(60);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        EmulatorAdmin.TestUser manager = newStaff("manager");
        String balance = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";

        assertDenied(put(balance, "59", customer));
        assertDenied(put(balance, "61", customer));
        assertDenied(put(balance, "10.5", customer));
        assertDenied(put(balance, "10", other));
        assertDenied(put(balance, "40", staff));
        assertDenied(put(balance, "-1", staff));
        // A balance changes only together with a new points record in the same update, so
        // a customer cannot spend 50 points without an order, and staff or managers cannot
        // add points without awarding a completed order.
        assertDenied(put(balance, "10", customer));
        assertDenied(put(balance, "64", staff));
        assertDenied(put(balance, "64", manager));
        assertEquals("60", EmulatorAdmin.get(balance).trim());
    }

    @Test
    public void transactionLink_cannotChangeOnItsOwnOrNameAnUnrelatedRecord() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(110);
        EmulatorAdmin.TestUser other = newCustomer(60);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String userPath = FirebaseNodes.USERS + "/" + customer.uid;
        String link = userPath + "/" + RewardsHelper.POINTS_LAST_TRANSACTION;
        String balance = userPath + "/pointsBalance";
        String spent = "rest-order-" + random();
        trackOrder(spent);
        assertAllowed(patchRoot(customer, redeemUpdate(customer, spent, spent, 60)));
        assertEquals(spent + "_redeem", EmulatorAdmin.get(link).replace("\"", "").trim());

        // The link alone, naming a new or an existing record.
        String unused = "rest-order-" + random();
        trackOrder(unused);
        assertDenied(put(link, JSONObject.quote(unused + "_redeem"), customer));
        assertDenied(put(link, JSONObject.quote(spent + "_redeem"), staff));
        assertDenied(EmulatorAdmin.requestAs("DELETE", link, null, null, customer));
        // A balance change justified by a record that was already used, or that does not exist.
        assertDenied(patchRoot(customer, JSONObject.quote(balance) + ":10,"
                + JSONObject.quote(link) + ":" + JSONObject.quote(spent + "_redeem")));
        assertDenied(patchRoot(staff, JSONObject.quote(balance) + ":72,"
                + JSONObject.quote(link) + ":" + JSONObject.quote(unused + "_earn")));
        // A new redeem record for another customer cannot pay for this customer's order.
        assertDenied(patchRoot(customer, redeemUpdate(customer, unused, unused, 10)
                .replace("\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\"",
                        "\"userID\":" + JSONObject.quote(other.uid) + ",\"orderID\"")));
        // Another user's link cannot be set to this customer's records.
        assertDenied(put(FirebaseNodes.USERS + "/" + other.uid + "/"
                + RewardsHelper.POINTS_LAST_TRANSACTION, JSONObject.quote(spent + "_redeem"),
                customer));
        // A new profile cannot start with a link.
        EmulatorAdmin.TestUser fresh = newAccount();
        assertDenied(put(FirebaseNodes.USERS + "/" + fresh.uid, "{\"userID\":"
                + JSONObject.quote(fresh.uid) + ",\"fullName\":\"Sam\",\"email\":"
                + JSONObject.quote(fresh.email) + ",\"role\":\"customer\",\"pointsBalance\":0,"
                + "\"pointsLastTransaction\":\"x_redeem\"}", fresh));

        assertEquals("60", EmulatorAdmin.get(balance).trim());
        assertEquals("60", EmulatorAdmin.get(FirebaseNodes.USERS + "/" + other.uid
                + "/pointsBalance").trim());
        assertEquals(spent + "_redeem", EmulatorAdmin.get(link).replace("\"", "").trim());
    }

    @Test
    public void bundledRedemptions_cannotShareOneDeduction() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(100);
        String first = "rest-order-" + random();
        String second = "rest-order-" + random();
        trackOrder(first);
        trackOrder(second);
        String balance = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";

        // Two reward orders in one update that pay 50 points once, or pay 100 points while
        // linking only one of the two redeem records.
        assertDenied(patchRoot(customer, redeemUpdate(customer, first, first, 50) + ","
                + redeemRecords(customer, second, second)));
        assertDenied(patchRoot(customer, redeemUpdate(customer, first, first, 0) + ","
                + redeemRecords(customer, second, second)));
        assertEquals("100", EmulatorAdmin.get(balance).trim());
        assertEquals("null", EmulatorAdmin.get(FirebaseNodes.ORDERS + "/" + first).trim());
        assertEquals("null", EmulatorAdmin.get(FirebaseNodes.ORDERS + "/" + second).trim());

        // Redeemed one after the other, each order pays its own 50 points.
        assertAllowed(patchRoot(customer, redeemUpdate(customer, first, first, 50)));
        assertAllowed(patchRoot(customer, redeemUpdate(customer, second, second, 0)));
        assertEquals("0", EmulatorAdmin.get(balance).trim());
    }

    @Test
    public void reward_requiresAtomicRedemptionTiedToTheOrder() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(60);
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String order = orderJson(orderId, customer.uid, 4.5, 4, true);
        String redeem = "{\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\":"
                + JSONObject.quote(orderId) + ",\"type\":\"redeem\",\"points\":-50}";
        String balancePath = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        String redeemPath = FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_redeem";

        // A free drink without paying points, or a redeem record without an order, is denied.
        assertDenied(put(orderPath, order, customer));
        assertDenied(put(redeemPath, redeem, customer));
        assertDenied(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + balancePath + "\":10"));
        assertDenied(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + redeemPath + "\":" + redeem));
        assertDenied(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + redeemPath + "\":" + redeem + ",\"" + balancePath + "\":20"));
        String linkPath = FirebaseNodes.USERS + "/" + customer.uid + "/"
                + RewardsHelper.POINTS_LAST_TRANSACTION;
        // All three parts, but without the link to the redeem record, or linking another one.
        assertDenied(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + redeemPath + "\":" + redeem + ",\"" + balancePath + "\":10"));
        assertDenied(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + redeemPath + "\":" + redeem + ",\"" + balancePath + "\":10,\"" + linkPath
                + "\":" + JSONObject.quote(orderId + "_earn")));
        assertEquals("null", EmulatorAdmin.get(orderPath).trim());
        assertEquals("60", EmulatorAdmin.get(balancePath).trim());

        // The order, the redeem record, the 50-point deduction and the link in one update.
        assertAllowed(patchRoot(customer, "\"" + orderPath + "\":" + order + ",\""
                + redeemPath + "\":" + redeem + ",\"" + balancePath + "\":10,\"" + linkPath
                + "\":" + JSONObject.quote(orderId + "_redeem")));
        assertEquals("10", EmulatorAdmin.get(balancePath).trim());
        assertTrue(EmulatorAdmin.getObject(orderPath).getBoolean("rewardApplied"));
    }

    @Test
    public void nonAtomicRedemption_isBlocked() throws Exception {
        // A redemption cannot be split into steps: the 50-point deduction, the redeem record
        // and the reward order are each refused on their own.
        EmulatorAdmin.TestUser customer = newCustomer(60);
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String balancePath = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        assertDenied(put(balancePath, "10", customer));
        assertEquals("60", EmulatorAdmin.get(balancePath).trim());
        assertDenied(put(FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_redeem",
                "{\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\":"
                        + JSONObject.quote(orderId) + ",\"type\":\"redeem\",\"points\":-50}",
                customer));
        assertDenied(put(FirebaseNodes.ORDERS + "/" + orderId,
                orderJson(orderId, customer.uid, 4.5, 4, true), customer));
    }

    @Test
    public void orders_mustBeOwnedWithPointsMatchingTheTotal() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser other = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;

        assertDenied(put(orderPath, orderJson(orderId, other.uid, 4.5, 4, false), customer));
        assertDenied(put(orderPath, orderJson(orderId, customer.uid, 4.5, 40, false), customer));
        assertDenied(put(orderPath, orderJson(orderId, customer.uid, 4.5, 3, false), customer));
        assertDenied(put(orderPath, orderJson(orderId, staff.uid, 4.5, 4, false), staff));
        assertDenied(put(orderPath, orderJson(orderId, customer.uid, 4.5, 4, false)
                .replace("\"Received\"", "\"Completed\""), customer));
        assertAllowed(put(orderPath, orderJson(orderId, customer.uid, 4.5, 4, false), customer));

        // Reads: own order and an own-UID query are allowed; anything broader is denied.
        assertAllowed(EmulatorAdmin.requestAs("GET", orderPath, null, null, customer));
        assertDenied(EmulatorAdmin.requestAs("GET", orderPath, null, null, other));
        assertAllowed(EmulatorAdmin.requestAs("GET", FirebaseNodes.ORDERS,
                "orderBy=%22userID%22&equalTo=" + quoted(customer.uid), null, customer));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.ORDERS,
                "orderBy=%22userID%22&equalTo=" + quoted(other.uid), null, customer));
        assertDenied(EmulatorAdmin.requestAs("GET", FirebaseNodes.ORDERS, null, null, customer));
        assertAllowed(EmulatorAdmin.requestAs("GET", FirebaseNodes.ORDERS, null, null, staff));

        // Customers cannot change status; staff can only move it forward.
        assertDenied(put(orderPath + "/status", "\"Preparing\"", customer));
        assertDenied(put(orderPath + "/status", "\"Ready\"", staff));
        assertAllowed(put(orderPath + "/status", "\"Preparing\"", staff));
        assertDenied(put(orderPath + "/status", "\"Received\"", staff));
    }

    @Test
    public void earnedPoints_mustMatchTheCompletedOrder() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        seed(orderPath, orderJson(orderId, customer.uid, 12.75, 12, false)
                .replace("\"Received\"", "\"Completed\""));
        String balancePath = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        String earnPath = FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn";

        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 99, 99)));
        assertDenied(patchRoot(customer, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 12)));
        assertAllowed(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 12)));
        assertEquals("12", EmulatorAdmin.get(balancePath).trim());
        // Points for an order are awarded only once.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 24)));
    }

    @Test
    public void taxRateSetting_onlyManagersSetANumberFromZeroToOne() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        EmulatorAdmin.TestUser manager = newStaff("manager");
        String tax = FirebaseNodes.SETTINGS + "/taxRate";
        seed(tax, "0.1");

        assertAllowed(EmulatorAdmin.requestAs("GET", tax, null, null, customer));
        assertDenied(put(tax, "0.12", customer));
        assertDenied(put(tax, "0.12", staff));
        assertDenied(put(tax, "-0.1", manager));
        assertDenied(put(tax, "1.5", manager));
        assertDenied(put(tax, "\"0.1\"", manager));
        assertDenied(EmulatorAdmin.requestAs("DELETE", tax, null, null, manager));
        assertDenied(EmulatorAdmin.requestAs("DELETE", FirebaseNodes.SETTINGS, null, null,
                manager));
        assertDenied(put(FirebaseNodes.SETTINGS, "{\"taxRate\":0.1}", manager));
        assertDenied(put(FirebaseNodes.SETTINGS + "/storeName", "\"BrewLoop\"", manager));
        assertEquals("0.1", EmulatorAdmin.get(tax).trim());

        assertAllowed(put(tax, "0.0825", manager));
        assertAllowed(put(tax, "0", manager));
        assertAllowed(put(tax, "1", manager));
        assertEquals("1", EmulatorAdmin.get(tax).trim());
    }

    @Test
    public void newOrders_needAPickupDateWhileUndatedLegacyOrdersStillProcess()
            throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser other = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        String order = orderJson(orderId, customer.uid, 4.5, 4, false);

        assertDenied(put(orderPath, order.replace("\"pickupDate\":\"2026-12-08\",", ""),
                customer));
        assertDenied(put(orderPath, order.replace("2026-12-08", "12/08/2026"), customer));
        assertDenied(put(orderPath, order.replace("2026-12-08", "2026-13-01"), customer));
        assertDenied(put(orderPath, order.replace("\"2026-12-08\"", "20261208"), customer));
        assertAllowed(put(orderPath, order, customer));
        assertDenied(put(orderPath + "/pickupDate", "\"2026-12-09\"", customer));
        assertDenied(put(orderPath + "/pickupDate", "\"2026-12-09\"", staff));
        assertDenied(EmulatorAdmin.requestAs("DELETE", orderPath + "/pickupDate", null, null,
                customer));
        assertEquals("2026-12-08", EmulatorAdmin.getObject(orderPath).getString("pickupDate"));

        // An order saved before pickup dates existed, as the shop owner's data would hold.
        String legacyId = "rest-order-" + random();
        trackOrder(legacyId);
        String legacyPath = FirebaseNodes.ORDERS + "/" + legacyId;
        seed(legacyPath, orderJson(legacyId, customer.uid, 12.75, 12, false)
                .replace("\"pickupDate\":\"2026-12-08\",", ""));
        assertAllowed(EmulatorAdmin.requestAs("GET", legacyPath, null, null, customer));
        assertAllowed(EmulatorAdmin.requestAs("GET", legacyPath, null, null, staff));
        assertDenied(EmulatorAdmin.requestAs("GET", legacyPath, null, null, other));
        assertDenied(put(legacyPath + "/status", "\"Preparing\"", customer));
        assertDenied(put(legacyPath + "/status", "\"Ready\"", staff));
        for (String status : new String[]{"Preparing", "Ready", "Completed"}) {
            assertAllowed(put(legacyPath + "/status", JSONObject.quote(status), staff));
        }
        assertDenied(put(legacyPath + "/pickupDate", "\"2026-12-08\"", customer));
        assertDenied(put(legacyPath + "/pickupDate", "\"2026-12-08\"", staff));
        String balancePath = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        assertAllowed(patchRoot(staff, earnUpdate(FirebaseNodes.POINTS_TRANSACTION + "/"
                + legacyId + "_earn", legacyPath, balancePath, customer, legacyId, 12, 12)));
        assertEquals("12", EmulatorAdmin.get(balancePath).trim());
    }

    @Test
    public void orderLines_rejectSoldOutAndMissingItemsAndTooManyShots() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String soldOutId = "rest-soldout-" + random();
        seed(FirebaseNodes.MENU_ITEMS + "/" + soldOutId,
                "{\"name\":\"Cold Brew\",\"category\":\"Iced\",\"description\":\"Test\","
                        + "\"basePrice\":4.5,\"isAvailable\":false,\"isCustomizable\":true}");
        // Older menu records have no availability flag; the app treats them as available.
        String unflaggedId = "rest-unflagged-" + random();
        seed(FirebaseNodes.MENU_ITEMS + "/" + unflaggedId,
                "{\"name\":\"Mocha\",\"category\":\"Hot\",\"description\":\"Test\","
                        + "\"basePrice\":4.5,\"isCustomizable\":true}");

        assertDenied(placeOrder(customer, soldOutId, 0));
        assertDenied(placeOrder(customer, "rest-missing-" + random(), 0));
        assertDenied(placeOrder(customer, menuItemId, 6));
        assertAllowed(placeOrder(customer, unflaggedId, 0));

        // An order placed while the item was available can still be processed after it
        // sells out, and its line can never be pointed at a different item.
        assertAllowed(placeOrder(customer, menuItemId, 5));
        String orderId = placeOrderId;
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        String linePath = FirebaseNodes.ORDER_ITEMS + "/" + orderId + "_1";
        EmulatorAdmin.put(FirebaseNodes.MENU_ITEMS + "/" + menuItemId + "/isAvailable", "false");
        assertAllowed(EmulatorAdmin.requestAs("GET", linePath, null, null, customer));
        assertAllowed(EmulatorAdmin.requestAs("GET", linePath, null, null, staff));
        for (String status : new String[]{"Preparing", "Ready", "Completed"}) {
            assertAllowed(put(orderPath + "/status", JSONObject.quote(status), staff));
        }
        assertDenied(put(linePath + "/itemID", JSONObject.quote(unflaggedId), customer));
        assertDenied(put(linePath + "/extraShots", "1", staff));
        assertEquals(menuItemId, EmulatorAdmin.getObject(linePath).getString("itemID"));
    }

    @Test
    public void zeroPointAward_writesTheLedgerWithoutABalanceChange() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        seed(orderPath, orderJson(orderId, customer.uid, 0.55, 0, false)
                .replace("\"Received\"", "\"Completed\""));
        String earnPath = FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn";
        String ledger = "{\"transactionID\":" + JSONObject.quote(orderId + "_earn")
                + ",\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\":"
                + JSONObject.quote(orderId) + ",\"type\":\"earn\",\"points\":0}";
        String award = JSONObject.quote(earnPath) + ":" + ledger + ","
                + JSONObject.quote(orderPath + "/pointsEarned") + ":0,"
                + JSONObject.quote(orderPath + "/pointsAwarded") + ":true";

        // The award flag without its ledger record in the same update is refused.
        assertDenied(put(orderPath + "/pointsAwarded", "true", staff));
        assertDenied(patchRoot(staff, award.replace(":0}", ":1}")));
        // A zero-point award changes no balance, so it must not move the transaction link.
        assertDenied(patchRoot(staff, award + "," + JSONObject.quote(FirebaseNodes.USERS + "/"
                + customer.uid + "/" + RewardsHelper.POINTS_LAST_TRANSACTION) + ":"
                + JSONObject.quote(orderId + "_earn")));
        assertAllowed(patchRoot(staff, award));
        assertDenied(patchRoot(staff, award));
        assertEquals("0", EmulatorAdmin.get(FirebaseNodes.USERS + "/" + customer.uid
                + "/pointsBalance").trim());
        assertTrue(EmulatorAdmin.getObject(orderPath).getBoolean("pointsAwarded"));
    }

    @Test
    public void award_mustChangeTheBalanceByExactlyTheLedgerPoints() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(5);
        EmulatorAdmin.TestUser other = newCustomer(5);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String orderId = "rest-order-" + random();
        trackOrder(orderId);
        String orderPath = FirebaseNodes.ORDERS + "/" + orderId;
        seed(orderPath, orderJson(orderId, customer.uid, 12.75, 12, false)
                .replace("\"Received\"", "\"Completed\""));
        String balancePath = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        String otherBalance = FirebaseNodes.USERS + "/" + other.uid + "/pointsBalance";
        String earnPath = FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn";

        // Too many points, too few, or the points sent to someone else's balance.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 99)));
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 6)));
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, otherBalance, customer,
                orderId, 12, 17)));
        // A ledger record and flag for the order, but no balance change at all.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 5).replace(",\"" + balancePath + "\":5", "")));
        // The right increase, but without the link to the earn record.
        String link = ",\"" + FirebaseNodes.USERS + "/" + customer.uid + "/"
                + RewardsHelper.POINTS_LAST_TRANSACTION + "\":" + JSONObject.quote(orderId + "_earn");
        assertDenied(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 17).replace(link, "")));
        assertEquals("5", EmulatorAdmin.get(balancePath).trim());

        // The app's own shape: a server-side increment of exactly the earned points.
        assertAllowed(patchRoot(staff, earnUpdate(earnPath, orderPath, balancePath, customer,
                orderId, 12, 0).replace("\"" + balancePath + "\":0",
                "\"" + balancePath + "\":{\".sv\":{\"increment\":12}}")));
        assertEquals("17", EmulatorAdmin.get(balancePath).trim());
        assertEquals("5", EmulatorAdmin.get(otherBalance).trim());
    }

    @Test
    public void concurrentRedemptions_onlySpendThePointsOnce() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(50);
        String first = "rest-order-" + random();
        String second = "rest-order-" + random();
        trackOrder(first);
        trackOrder(second);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> a = pool.submit(() -> redeem(customer, first));
            Future<Integer> b = pool.submit(() -> redeem(customer, second));
            int one = a.get(30, TimeUnit.SECONDS);
            int two = b.get(30, TimeUnit.SECONDS);
            assertTrue("Exactly one redemption must succeed, got " + one + " and " + two,
                    (one == 200) ^ (two == 200));
            assertDenied(one == 200 ? two : one);
        } finally {
            pool.shutdownNow();
        }
        assertEquals("0", EmulatorAdmin.get(FirebaseNodes.USERS + "/" + customer.uid
                + "/pointsBalance").trim());
    }

    @Test
    public void menuPrice_mustBeANumberOfAtLeastOneCentAndOnlyManagersEditTheMenu()
            throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        EmulatorAdmin.TestUser manager = newStaff("manager");
        String itemPath = FirebaseNodes.MENU_ITEMS + "/rest-price-" + random();
        createdPaths.add(itemPath);
        String product = "{\"name\":\"Scone\",\"category\":\"Bakery\",\"description\":\"Test\","
                + "\"basePrice\":PRICE,\"isAvailable\":true,\"isCustomizable\":false}";

        assertDenied(put(itemPath, product.replace("PRICE", "0"), manager));
        assertDenied(put(itemPath, product.replace("PRICE", "0.001"), manager));
        assertDenied(put(itemPath, product.replace("PRICE", "-4.5"), manager));
        assertDenied(put(itemPath, product.replace("PRICE", "\"4.5\""), manager));
        assertDenied(put(itemPath, product.replace("PRICE", "4.5"), customer));
        assertDenied(put(itemPath, product.replace("PRICE", "4.5"), staff));
        assertEquals("null", EmulatorAdmin.get(itemPath).trim());

        assertAllowed(put(itemPath, product.replace("PRICE", "0.01"), manager));
        assertAllowed(put(itemPath, product.replace("PRICE", "4.5"), manager));
        assertDenied(put(itemPath + "/basePrice", "0", manager));
        assertAllowed(put(itemPath + "/basePrice", "5.25", manager));
        assertEquals("5.25", EmulatorAdmin.get(itemPath + "/basePrice").trim());

        // Records saved before the rule are not migrated: a manager can still sell out,
        // restock and delete one whose price would now be refused.
        String legacyPath = FirebaseNodes.MENU_ITEMS + "/rest-legacy-" + random();
        seed(legacyPath, product.replace("PRICE", "0"));
        assertAllowed(put(legacyPath + "/isAvailable", "false", manager));
        assertAllowed(put(legacyPath + "/isAvailable", "true", manager));
        assertDenied(put(legacyPath + "/isAvailable", "false", staff));
        assertAllowed(EmulatorAdmin.requestAs("DELETE", legacyPath, null, null, manager));
        assertEquals("null", EmulatorAdmin.get(legacyPath).trim());
    }

    @Test
    public void earnLedger_mustNameTheAwardedOrderItsCustomerAndTheEarnType() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(0);
        EmulatorAdmin.TestUser other = newCustomer(0);
        EmulatorAdmin.TestUser staff = newStaff("staff");
        String first = "rest-order-" + random();
        String second = "rest-order-" + random();
        trackOrder(first);
        trackOrder(second);
        String firstPath = FirebaseNodes.ORDERS + "/" + first;
        String secondPath = FirebaseNodes.ORDERS + "/" + second;
        for (String id : new String[]{first, second}) {
            seed(FirebaseNodes.ORDERS + "/" + id, orderJson(id, customer.uid, 12.75, 12, false)
                    .replace("\"Received\"", "\"Completed\""));
        }
        String balance = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";
        String otherBalance = FirebaseNodes.USERS + "/" + other.uid + "/pointsBalance";
        String earnPath = FirebaseNodes.POINTS_TRANSACTION + "/" + first + "_earn";

        // The first order's record claiming the second order, or awarding the second order.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, firstPath, balance, customer,
                second, 12, 12)));
        assertDenied(patchRoot(staff, earnUpdate(earnPath, secondPath, balance, customer,
                first, 12, 12)));
        // The order's points credited to a different customer.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, firstPath, otherBalance, other,
                first, 12, 12)));
        // An earn written as a redemption.
        assertDenied(patchRoot(staff, earnUpdate(earnPath, firstPath, balance, customer,
                first, 12, 12).replace("\"type\":\"earn\"", "\"type\":\"redeem\"")));
        assertEquals("0", EmulatorAdmin.get(balance).trim());
        assertEquals("0", EmulatorAdmin.get(otherBalance).trim());

        assertAllowed(patchRoot(staff, earnUpdate(earnPath, firstPath, balance, customer,
                first, 12, 12)));
        assertEquals("12", EmulatorAdmin.get(balance).trim());
        assertEquals("0", EmulatorAdmin.get(otherBalance).trim());
        assertTrue(EmulatorAdmin.getObject(firstPath).getBoolean("pointsAwarded"));
        assertFalse(EmulatorAdmin.getObject(secondPath).getBoolean("pointsAwarded"));
    }

    @Test
    public void redeemLedger_cannotBeReusedOrNameAnotherOrderOrCustomer() throws Exception {
        EmulatorAdmin.TestUser customer = newCustomer(120);
        EmulatorAdmin.TestUser other = newCustomer(120);
        String first = "rest-order-" + random();
        String second = "rest-order-" + random();
        String third = "rest-order-" + random();
        trackOrder(first);
        trackOrder(second);
        trackOrder(third);
        String balance = FirebaseNodes.USERS + "/" + customer.uid + "/pointsBalance";

        assertAllowed(patchRoot(customer, redeemUpdate(customer, first, first, 70)));
        assertEquals("70", EmulatorAdmin.get(balance).trim());

        // A second reward order that reuses the first order's redeem record.
        assertDenied(patchRoot(customer, redeemUpdate(customer, second, first, 20)));
        // A reward order whose redeem record belongs to a different order.
        assertDenied(patchRoot(customer, redeemUpdate(customer, second, third, 20)));
        // A redeem record naming another customer, while this customer's points are spent.
        assertDenied(patchRoot(customer, redeemUpdate(customer, second, second, 20)
                .replace("\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\"",
                        "\"userID\":" + JSONObject.quote(other.uid) + ",\"orderID\"")));
        // The right record but a deduction other than 50 points.
        assertDenied(patchRoot(customer, redeemUpdate(customer, second, second, 30)));
        assertEquals("70", EmulatorAdmin.get(balance).trim());
        assertEquals("120", EmulatorAdmin.get(FirebaseNodes.USERS + "/" + other.uid
                + "/pointsBalance").trim());
        assertEquals("null", EmulatorAdmin.get(FirebaseNodes.ORDERS + "/" + second).trim());

        assertAllowed(patchRoot(customer, redeemUpdate(customer, second, second, 20)));
        assertEquals("20", EmulatorAdmin.get(balance).trim());
    }

    // Helpers

    /**
     * Places a new one-line order for an item in a single update, as OrderRepository does.
     *
     * @return the HTTP status of the update
     */
    private int placeOrder(@NonNull EmulatorAdmin.TestUser customer, @NonNull String itemId,
                           int extraShots) throws Exception {
        placeOrderId = "rest-order-" + random();
        trackOrder(placeOrderId);
        String lineId = placeOrderId + "_1";
        createdPaths.add(FirebaseNodes.ORDER_ITEMS + "/" + lineId);
        String line = "{\"orderItemID\":" + JSONObject.quote(lineId) + ",\"orderID\":"
                + JSONObject.quote(placeOrderId) + ",\"itemID\":" + JSONObject.quote(itemId)
                + ",\"size\":\"Small\",\"milkType\":\"n/a\",\"extraShots\":" + extraShots
                + ",\"quantity\":1,\"itemTotal\":4.5}";
        return patchRoot(customer, JSONObject.quote(FirebaseNodes.ORDERS + "/" + placeOrderId)
                + ":" + orderJson(placeOrderId, customer.uid, 4.5, 4, false) + ","
                + JSONObject.quote(FirebaseNodes.ORDER_ITEMS + "/" + lineId) + ":" + line);
    }

    /**
     * Sends one reward redemption the way OrderRepository writes it: the order, its redeem
     * record, the balance 50 points lower and the link to the record, in a single update.
     *
     * @return the HTTP status of the update
     */
    private static int redeem(@NonNull EmulatorAdmin.TestUser customer, @NonNull String orderId)
            throws Exception {
        return patchRoot(customer, redeemUpdate(customer, orderId, orderId, 0));
    }

    /**
     * Builds the multi-path update that places a reward order, shaped like OrderRepository's:
     * the order, a redeem record, the customer's new balance, and the customer's
     * {@code pointsLastTransaction} link to the redeem record.
     *
     * @param orderId       the reward order to create
     * @param ledgerOrderId the order the redeem record is stored under and names; the same as
     *                      {@code orderId} for a legitimate redemption
     * @param newBalance    the balance written in the same update
     * @return the body of the update, without the surrounding braces
     */
    @NonNull
    private static String redeemUpdate(@NonNull EmulatorAdmin.TestUser customer,
                                       @NonNull String orderId, @NonNull String ledgerOrderId,
                                       int newBalance) {
        String userPath = FirebaseNodes.USERS + "/" + customer.uid;
        return redeemRecords(customer, orderId, ledgerOrderId) + ","
                + JSONObject.quote(userPath + "/pointsBalance") + ":" + newBalance + ","
                + JSONObject.quote(userPath + "/" + RewardsHelper.POINTS_LAST_TRANSACTION) + ":"
                + JSONObject.quote(ledgerOrderId + "_redeem");
    }

    /**
     * Builds only the reward order and its redeem record, without any balance change or link,
     * for combining several redemptions into one update.
     *
     * @return the body of the update, without the surrounding braces
     */
    @NonNull
    private static String redeemRecords(@NonNull EmulatorAdmin.TestUser customer,
                                        @NonNull String orderId, @NonNull String ledgerOrderId) {
        String ledger = "{\"userID\":" + JSONObject.quote(customer.uid) + ",\"orderID\":"
                + JSONObject.quote(ledgerOrderId) + ",\"type\":\"redeem\",\"points\":-50}";
        return JSONObject.quote(FirebaseNodes.ORDERS + "/" + orderId) + ":"
                + orderJson(orderId, customer.uid, 4.5, 4, true) + ","
                + JSONObject.quote(FirebaseNodes.POINTS_TRANSACTION + "/" + ledgerOrderId
                + "_redeem") + ":" + ledger;
    }

    /**
     * Builds the multi-path update that awards points for a completed order, shaped like
     * RewardsHelper's: the earn record, the order's points and award flag, the new balance
     * and, for a positive award, the customer's {@code pointsLastTransaction} link to the
     * earn record.
     *
     * @return the body of the update, without the surrounding braces
     */
    @NonNull
    private static String earnUpdate(String earnPath, String orderPath, String balancePath,
                                     EmulatorAdmin.TestUser customer, String orderId,
                                     int points, int newBalance) {
        String link = points > 0 ? ",\"" + FirebaseNodes.USERS + "/" + customer.uid + "/"
                + RewardsHelper.POINTS_LAST_TRANSACTION + "\":"
                + JSONObject.quote(earnPath.substring(earnPath.lastIndexOf('/') + 1)) : "";
        return "\"" + earnPath + "\":{\"userID\":" + JSONObject.quote(customer.uid)
                + ",\"orderID\":" + JSONObject.quote(orderId) + ",\"type\":\"earn\",\"points\":"
                + points + "},\"" + orderPath + "/pointsEarned\":" + points + ",\"" + orderPath
                + "/pointsAwarded\":true,\"" + balancePath + "\":" + newBalance + link;
    }

    /**
     * Builds an order record.
     *
     * @return the order as JSON
     */
    @NonNull
    private static String orderJson(String orderId, String uid, double total, int points,
                                    boolean rewardApplied) {
        return "{\"orderID\":" + JSONObject.quote(orderId) + ",\"userID\":"
                + JSONObject.quote(uid) + ",\"status\":\"Received\",\"pickupDate\":\"2026-12-08\","
                + "\"pickupTime\":\"09:30\","
                + "\"totalPrice\":" + total + ",\"pointsEarned\":" + points
                + ",\"rewardApplied\":" + rewardApplied + ",\"pointsAwarded\":false}";
    }

    /** Creates an Authentication account with no profile. */
    @NonNull
    private EmulatorAdmin.TestUser newAccount() throws Exception {
        EmulatorAdmin.TestUser user = EmulatorAdmin.signUp(
                "rest-" + random() + "@example.com", UUID.randomUUID().toString());
        createdUids.add(user.uid);
        return user;
    }

    /** Creates an account with a customer profile seeded by the administrator. */
    @NonNull
    private EmulatorAdmin.TestUser newCustomer(int points) throws Exception {
        return withProfile(newAccount(), "customer", points);
    }

    /** Creates an account with a staff or manager profile seeded by the administrator. */
    @NonNull
    private EmulatorAdmin.TestUser newStaff(@NonNull String role) throws Exception {
        return withProfile(newAccount(), role, 0);
    }

    @NonNull
    private EmulatorAdmin.TestUser withProfile(@NonNull EmulatorAdmin.TestUser user,
                                               @NonNull String role, int points) throws Exception {
        EmulatorAdmin.put(FirebaseNodes.USERS + "/" + user.uid, "{\"userID\":"
                + JSONObject.quote(user.uid) + ",\"fullName\":\"Test\",\"email\":"
                + JSONObject.quote(user.email) + ",\"role\":" + JSONObject.quote(role)
                + ",\"pointsBalance\":" + points + "}");
        return user;
    }

    private void seed(@NonNull String path, @NonNull String json) throws Exception {
        createdPaths.add(path);
        EmulatorAdmin.put(path, json);
    }

    /** Records an order's paths so they are deleted after the test. */
    private void trackOrder(@NonNull String orderId) {
        createdPaths.add(FirebaseNodes.ORDERS + "/" + orderId);
        createdPaths.add(FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_redeem");
        createdPaths.add(FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn");
    }

    private static int put(@NonNull String path, @NonNull String json,
                           @Nullable EmulatorAdmin.TestUser user) throws Exception {
        return EmulatorAdmin.requestAs("PUT", path, null, json, user);
    }

    /** Sends a multi-path update at the database root, applied atomically or not at all. */
    private static int patchRoot(@NonNull EmulatorAdmin.TestUser user, @NonNull String body)
            throws Exception {
        return EmulatorAdmin.requestAs("PATCH", "", null, "{" + body + "}", user);
    }

    @NonNull
    private static String quoted(@NonNull String value) {
        return "%22" + value + "%22";
    }

    @NonNull
    private static String random() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static void assertDenied(int code) {
        assertTrue("Expected the rules to deny the request, got HTTP " + code,
                code == 401 || code == 403);
    }

    private static void assertAllowed(int code) {
        assertEquals("Expected the rules to allow the request", 200, code);
    }
}
