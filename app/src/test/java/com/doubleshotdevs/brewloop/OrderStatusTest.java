package com.doubleshotdevs.brewloop;

import org.junit.Test;
import static org.junit.Assert.*;

/** Tests the shared order-status workflow without Android or Firebase. */
public class OrderStatusTest {
    /** Verifies that a received order advances to Preparing. */
    @Test public void receivedAdvancesToPreparing() {
        // Compare the expected next state with the actual result.
        assertEquals(OrderStatus.PREPARING, OrderStatus.next(OrderStatus.RECEIVED));
    }
    /** Verifies that a preparing order advances to Ready. */
    @Test public void preparingAdvancesToReady() {
        // Check the second transition in the workflow.
        assertEquals(OrderStatus.READY, OrderStatus.next(OrderStatus.PREPARING));
    }
    /** Verifies that a ready order advances to Completed. */
    @Test public void readyAdvancesToCompleted() {
        // Check the final allowed transition.
        assertEquals(OrderStatus.COMPLETED, OrderStatus.next(OrderStatus.READY));
    }
    /**
     * Verifies that a completed order has no next status and shows its terminal action label.
     */
    @Test public void completedHasNoNextStep() {
        // A completed order must not advance again.
        assertNull(OrderStatus.next(OrderStatus.COMPLETED));
        assertEquals("Order Completed", OrderStatus.nextAction(OrderStatus.COMPLETED));
    }
    /** Verifies that invalid and missing statuses cannot advance. */
    @Test public void invalidAndMissingStatusCannotAdvance() {
        // Both an unsupported status and null must return no next step.
        assertNull(OrderStatus.next("Cancelled"));
        assertNull(OrderStatus.next(null));
    }
    /** Verifies that only Received, Preparing, and Ready count as active. */
    @Test public void onlyUnfinishedOrdersAreActive() {
        // All three unfinished statuses should be active.
        assertTrue(OrderStatus.isActive(OrderStatus.RECEIVED));
        assertTrue(OrderStatus.isActive(OrderStatus.PREPARING));
        assertTrue(OrderStatus.isActive(OrderStatus.READY));
        // Completed, missing, and unrecognized statuses must not be active.
        assertFalse(OrderStatus.isActive(OrderStatus.COMPLETED));
        assertFalse(OrderStatus.isActive(null));
        assertFalse(OrderStatus.isActive("Unknown"));
    }
    /**
     * Verifies the staff action labels and customer-friendly Ready and missing-status labels.
     */
    @Test public void staffActionsAndCustomerReadyLabelAreCorrect() {
        // Verify button labels for each unfinished state.
        assertEquals("Mark Preparing", OrderStatus.nextAction(OrderStatus.RECEIVED));
        assertEquals("Mark Ready", OrderStatus.nextAction(OrderStatus.PREPARING));
        assertEquals("Mark Completed", OrderStatus.nextAction(OrderStatus.READY));
        // Verify customer-facing status text.
        assertEquals("Ready for Pickup", OrderStatus.displayName(OrderStatus.READY));
        assertEquals("Unknown", OrderStatus.displayName(null));
    }
}