package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Unit tests for the points updates built by {@link RewardsHelper#buildAwardUpdate} and
 * {@link OrderRepository#buildOrderUpdate}: every balance change carries the customer's
 * {@code pointsLastTransaction} link to the new transaction record in the same update.
 */
public class RewardTransactionLinkTest {

    private static final String LINK = "Users/uid1/" + RewardsHelper.POINTS_LAST_TRANSACTION;

    private static Set<String> keys(String... keys) {
        Set<String> set = new HashSet<>();
        Collections.addAll(set, keys);
        return set;
    }

    @Test
    public void positiveAward_linksTheEarnRecordAlongsideTheIncrement() {
        Map<String, Object> update = RewardsHelper.buildAwardUpdate("ord1", "uid1", 12);

        assertEquals(keys("PointsTransaction/ord1_earn", "Users/uid1/pointsBalance", LINK,
                "Orders/ord1/pointsEarned", "Orders/ord1/pointsAwarded"), update.keySet());
        assertEquals("ord1_earn", update.get(LINK));
        PointsTransaction earn = (PointsTransaction) update.get("PointsTransaction/ord1_earn");
        assertEquals("ord1_earn", earn.transactionID);
        assertEquals("uid1", earn.userID);
        assertEquals("ord1", earn.orderID);
        assertEquals("earn", earn.type);
        assertEquals(12, earn.points);
        assertEquals(12, update.get("Orders/ord1/pointsEarned"));
        assertEquals(true, update.get("Orders/ord1/pointsAwarded"));
    }

    @Test
    public void zeroPointAward_writesNoBalanceAndNoLink() {
        Map<String, Object> update = RewardsHelper.buildAwardUpdate("ord1", "uid1", 0);

        assertEquals(keys("PointsTransaction/ord1_earn", "Orders/ord1/pointsEarned",
                "Orders/ord1/pointsAwarded"), update.keySet());
        assertEquals(0, ((PointsTransaction) update.get("PointsTransaction/ord1_earn")).points);
    }

    @Test
    public void rewardOrder_linksTheRedeemRecordAlongsideTheDeduction() {
        List<OrderItem> lines = OrderRepository.copyLines("ord1", Collections.singletonList(
                new OrderItem(null, "m001", "Small", "n/a", 0, 1, 4.50)));
        Map<String, Object> update = OrderRepository.buildOrderUpdate("ord1", "uid1",
                "2026-12-09", "09:30", lines, true, 60, 0.1);

        assertEquals("ord1_redeem", update.get(LINK));
        assertEquals(10, update.get("Users/uid1/pointsBalance"));
        PointsTransaction redeem =
                (PointsTransaction) update.get(FirebaseNodes.POINTS_TRANSACTION + "/ord1_redeem");
        assertEquals("redeem", redeem.type);
        assertEquals(-RewardsHelper.POINTS_FOR_FREE_DRINK, redeem.points);
        assertEquals("uid1", redeem.userID);
        assertEquals("ord1", redeem.orderID);
        // The order, its line, the record, the balance and the link: one atomic update.
        assertEquals(5, update.size());
        Order order = (Order) update.get(FirebaseNodes.ORDERS + "/ord1");
        assertTrue(order.rewardApplied);
        assertEquals(0.0, order.totalPrice, 0);
    }

    @Test
    public void ordinaryOrder_touchesNoPointsOrLink() {
        List<OrderItem> lines = OrderRepository.copyLines("ord1", Collections.singletonList(
                new OrderItem(null, "m001", "Small", "n/a", 0, 1, 4.50)));
        Map<String, Object> update = OrderRepository.buildOrderUpdate("ord1", "uid1",
                "2026-12-09", "09:30", lines, false, 60, 0.1);

        assertFalse(update.containsKey(LINK));
        assertFalse(update.containsKey("Users/uid1/pointsBalance"));
        assertEquals(2, update.size());
    }
}
