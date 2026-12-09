package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs the app's own reward code, {@link OrderRepository#submitOrder} with a reward and
 * {@link RewardsHelper#awardPoints}, against the local emulators with the project's
 * {@code database.rules.json}, to confirm the rules accept exactly what the app writes.
 *
 * <p>Runs only in the {@code emulator} build variant. Accounts, profiles, the menu item and
 * orders use random IDs and are deleted afterwards. Profiles with points and the staff profile
 * are seeded with emulator administrator access, as the shop owner would do in the Console.</p>
 */
@RunWith(AndroidJUnit4.class)
public class RewardsAppPathEmulatorTest {

    private static final long WAIT_SECONDS = 20;
    private static final String LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final String PICKUP_DATE = LocalDate.now().plusDays(1).toString();
    private static final String PICKUP = "09:30";

    private FirebaseAuth auth;
    private FirebaseDatabase database;
    private final List<String> uids = new ArrayList<>();
    private final List<String> seededPaths = new ArrayList<>();
    private final List<String> orderIds = new ArrayList<>();
    private String latteId;

    /**
     * Skips the test unless this is the emulator build, then seeds a menu item and the tax rate.
     *
     * @throws Exception if seeding fails
     */
    @Before
    public void setUp() throws Exception {
        assumeTrue("Not the emulator build variant", FirebaseEnvironment.isLocalTestMode());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission(context.getPackageName(), LOCAL_NETWORK_PERMISSION);
        auth = FirebaseAccess.auth();
        database = FirebaseAccess.database();
        auth.signOut();
        latteId = "reward-latte-" + UUID.randomUUID().toString().substring(0, 8);
        seed(FirebaseNodes.MENU_ITEMS + "/" + latteId,
                "{\"name\":\"Latte\",\"category\":\"Hot Coffee\",\"description\":\"Test\","
                        + "\"basePrice\":4.5,\"isAvailable\":true,\"isCustomizable\":true}");
        seed(FirebaseNodes.SETTINGS + "/taxRate", "0.1");
    }

    /**
     * Deletes everything this test created, even if it failed.
     *
     * @throws Exception if cleanup fails
     */
    @After
    public void cleanUp() throws Exception {
        if (auth == null) {
            return;
        }
        auth.signOut();
        for (String orderId : orderIds) {
            EmulatorAdmin.delete(FirebaseNodes.ORDERS + "/" + orderId);
            EmulatorAdmin.delete(FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_redeem");
            EmulatorAdmin.delete(FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn");
            JSONObject items = EmulatorAdmin.getObject(FirebaseNodes.ORDER_ITEMS);
            if (items != null) {
                for (Iterator<String> keys = items.keys(); keys.hasNext(); ) {
                    String key = keys.next();
                    if (key.startsWith(orderId + "_")) {
                        EmulatorAdmin.delete(FirebaseNodes.ORDER_ITEMS + "/" + key);
                    }
                }
            }
        }
        for (String path : seededPaths) {
            EmulatorAdmin.delete(path);
        }
        for (String uid : uids) {
            EmulatorAdmin.delete(FirebaseNodes.USERS + "/" + uid);
            EmulatorAdmin.deleteAccount(uid);
        }
    }

    @Test
    public void rewardOrder_spendsFiftyPointsOnceAndItsZeroPointAwardLeavesTheBalance()
            throws Exception {
        String customer = newSignedInAccount();
        seedProfile(customer, "customer", 60);
        List<OrderItem> lines = Collections.singletonList(
                new OrderItem(null, latteId, "Small", "n/a", 0, 1, 4.50));

        // The app's reward checkout: order, line, redeem record and -50 points in one update.
        String orderId = newOrderId();
        OrderSubmitResult placed = submit(orderId, lines, true);
        assertEquals(OrderSubmitResult.Status.PLACED, placed.getStatus());
        assertEquals(10, balance(customer));
        JSONObject order = EmulatorAdmin.getObject(FirebaseNodes.ORDERS + "/" + orderId);
        assertNotNull(order);
        assertTrue(order.getBoolean("rewardApplied"));
        // The $4.50 drink is fully covered, so the order is free and worth no points.
        assertEquals(0.0, order.getDouble("totalPrice"), 0);
        assertEquals(0, order.getInt("pointsEarned"));
        JSONObject redeem = EmulatorAdmin.getObject(
                FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_redeem");
        assertNotNull(redeem);
        assertEquals(-50, redeem.getInt("points"));
        assertEquals(customer, redeem.getString("userID"));
        // The profile, seeded without a link as older profiles are, now links the redemption.
        assertEquals(orderId + "_redeem", link(customer));

        // With 10 points left, a second reward order is not placed and costs nothing.
        String secondId = newOrderId();
        assertFalse(submit(secondId, lines, true).isPlaced());
        assertEquals(10, balance(customer));
        assertNull(EmulatorAdmin.getObject(FirebaseNodes.ORDERS + "/" + secondId));
        assertNull(EmulatorAdmin.getObject(
                FirebaseNodes.POINTS_TRANSACTION + "/" + secondId + "_redeem"));

        // Staff complete the free order; the app's award writes a 0-point record only.
        String staff = newSignedInAccount();
        seedProfile(staff, "staff", 0);
        DatabaseReference status = database.getReference(FirebaseNodes.ORDERS)
                .child(orderId).child("status");
        for (String next : new String[]{"Preparing", "Ready", "Completed"}) {
            Tasks.await(status.setValue(next), WAIT_SECONDS, TimeUnit.SECONDS);
        }
        assertEquals("0 points awarded.", award(orderId));
        JSONObject earn = EmulatorAdmin.getObject(
                FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn");
        assertNotNull(earn);
        assertEquals(0, earn.getInt("points"));
        assertTrue(EmulatorAdmin.getObject(FirebaseNodes.ORDERS + "/" + orderId)
                .getBoolean("pointsAwarded"));
        assertEquals(10, balance(customer));
        // No balance change, so the link still names the redemption.
        assertEquals(orderId + "_redeem", link(customer));

        // Running the award again changes nothing.
        assertEquals("Points already awarded.", award(orderId));
        assertEquals(10, balance(customer));
    }

    @Test
    public void positiveAward_addsThePointsOnceAndLinksTheEarnRecord() throws Exception {
        String customer = newSignedInAccount();
        seedProfile(customer, "customer", 3);
        String orderId = newOrderId();
        // Two $4.50 drinks plus 10% tax: $9.90, worth 9 points.
        assertEquals(OrderSubmitResult.Status.PLACED, submit(orderId, Collections.singletonList(
                new OrderItem(null, latteId, "Small", "n/a", 0, 2, 9.00)), false).getStatus());
        assertEquals(3, balance(customer));
        assertNull(link(customer));

        String staff = newSignedInAccount();
        seedProfile(staff, "staff", 0);
        DatabaseReference status = database.getReference(FirebaseNodes.ORDERS)
                .child(orderId).child("status");
        for (String next : new String[]{"Preparing", "Ready", "Completed"}) {
            Tasks.await(status.setValue(next), WAIT_SECONDS, TimeUnit.SECONDS);
        }
        assertEquals("9 points awarded.", award(orderId));
        assertEquals(12, balance(customer));
        assertEquals(orderId + "_earn", link(customer));
        JSONObject earn = EmulatorAdmin.getObject(
                FirebaseNodes.POINTS_TRANSACTION + "/" + orderId + "_earn");
        assertNotNull(earn);
        assertEquals(9, earn.getInt("points"));
        assertEquals(customer, earn.getString("userID"));

        assertEquals("Points already awarded.", award(orderId));
        assertEquals(12, balance(customer));
    }

    @Test
    public void simultaneousRewardCheckouts_spendTheSameFiftyPointsOnlyOnce() throws Exception {
        String customer = newSignedInAccount();
        seedProfile(customer, "customer", 50);
        List<OrderItem> lines = Collections.singletonList(
                new OrderItem(null, latteId, "Small", "n/a", 0, 1, 4.50));
        String first = newOrderId();
        String second = newOrderId();

        // Both checkouts read 50 points before either writes; the rules accept only one.
        List<OrderSubmitResult> results = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(2);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            OrderRepository repository = new OrderRepository();
            repository.submitOrder(first, PICKUP_DATE, PICKUP, lines, true, r -> {
                results.add(r);
                done.countDown();
            });
            repository.submitOrder(second, PICKUP_DATE, PICKUP, lines, true, r -> {
                results.add(r);
                done.countDown();
            });
        });
        assertTrue("Both checkouts must finish", done.await(WAIT_SECONDS + 5, TimeUnit.SECONDS));

        int placed = 0;
        for (OrderSubmitResult result : results) {
            if (result.getStatus() == OrderSubmitResult.Status.PLACED) {
                placed++;
            }
        }
        assertEquals("Exactly one reward checkout must be placed", 1, placed);
        assertEquals(0, balance(customer));
        boolean firstPlaced = EmulatorAdmin.getObject(FirebaseNodes.ORDERS + "/" + first) != null;
        boolean secondPlaced = EmulatorAdmin.getObject(FirebaseNodes.ORDERS + "/" + second) != null;
        assertTrue("Exactly one reward order must exist", firstPlaced ^ secondPlaced);
        String winner = firstPlaced ? first : second;
        String loser = firstPlaced ? second : first;
        assertEquals(winner + "_redeem", link(customer));
        assertNull(EmulatorAdmin.getObject(
                FirebaseNodes.POINTS_TRANSACTION + "/" + loser + "_redeem"));
    }

    // Helpers

    /** Creates an Authentication account, signs it in, and returns its UID. */
    private String newSignedInAccount() throws Exception {
        FirebaseUser user = Tasks.await(auth.createUserWithEmailAndPassword(
                "rewards-" + UUID.randomUUID() + "@example.com", UUID.randomUUID().toString()),
                WAIT_SECONDS, TimeUnit.SECONDS).getUser();
        assertNotNull(user);
        uids.add(user.getUid());
        return user.getUid();
    }

    private void seedProfile(String uid, String role, int points) throws Exception {
        EmulatorAdmin.put(FirebaseNodes.USERS + "/" + uid, "{\"userID\":" + JSONObject.quote(uid)
                + ",\"fullName\":\"Test\",\"email\":\"test@example.com\",\"role\":"
                + JSONObject.quote(role) + ",\"pointsBalance\":" + points + "}");
    }

    private void seed(String path, String json) throws Exception {
        seededPaths.add(path);
        EmulatorAdmin.put(path, json);
    }

    private String newOrderId() {
        String orderId = new OrderRepository().newOrderId();
        orderIds.add(orderId);
        return orderId;
    }

    private static int balance(String uid) throws Exception {
        JSONObject profile = EmulatorAdmin.getObject(FirebaseNodes.USERS + "/" + uid);
        assertNotNull(profile);
        return profile.getInt("pointsBalance");
    }

    /** @return the profile's transaction link, or {@code null} if it has none */
    private static String link(String uid) throws Exception {
        JSONObject profile = EmulatorAdmin.getObject(FirebaseNodes.USERS + "/" + uid);
        assertNotNull(profile);
        return profile.has(RewardsHelper.POINTS_LAST_TRANSACTION)
                ? profile.getString(RewardsHelper.POINTS_LAST_TRANSACTION) : null;
    }

    private OrderSubmitResult submit(String orderId, List<OrderItem> lines, boolean useReward)
            throws InterruptedException {
        AtomicReference<OrderSubmitResult> result = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                new OrderRepository().submitOrder(orderId, PICKUP_DATE, PICKUP, lines, useReward,
                        r -> {
                            result.set(r);
                            done.countDown();
                        }));
        assertTrue("No submit result", done.await(WAIT_SECONDS + 5, TimeUnit.SECONDS));
        return result.get();
    }

    /** Runs {@link RewardsHelper#awardPoints} and returns its message; fails if it reports failure. */
    private static String award(String orderId) throws InterruptedException {
        AtomicReference<String> message = new AtomicReference<>();
        AtomicReference<Boolean> ok = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                RewardsHelper.awardPoints(orderId, (awarded, text) -> {
                    ok.set(awarded);
                    message.set(text);
                    done.countDown();
                }));
        assertTrue("No award result", done.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertTrue("Award failed: " + message.get(), Boolean.TRUE.equals(ok.get()));
        return message.get();
    }
}
