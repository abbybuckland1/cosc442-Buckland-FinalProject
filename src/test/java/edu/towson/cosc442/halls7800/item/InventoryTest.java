package edu.towson.cosc442.halls7800.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InventoryTest {

    @Test
    /**
     * Verifies that adding multiple potions of the same kind merges them into a single inventory slot with combined quantity.
     */
    void matchingPotionsShareOneSlot() {
        Inventory pack = new Inventory(5);

        pack.add(new Potion(Potion.Kind.HEALING, 1));
        pack.add(new Potion(Potion.Kind.HEALING, 2));

        assertEquals(1, pack.size());
        assertEquals(3, pack.get(0).quantity());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 27})
    /**
     * Ensures that creating an inventory with capacity outside the valid slot range throws an exception.
     * @param capacity The attempted capacity for the inventory.
     */
    void rejectsCapacityOutsideTheAddressableSlotRange(int capacity) {
        assertThrows(IllegalArgumentException.class, () -> new Inventory(capacity));
    }

    @Test
    /**
     * Tests that the inventory fills all slots including the last and keeps identical weapons in separate slots without merging.
     */
    void fillsLastAddressableSlotAndKeepsIdenticalWeaponsSeparate() {
        Inventory pack = new Inventory(26);
        for (int slot = 0; slot < 25; slot++) {
            assertTrue(pack.add(new Weapon(Weapon.Kind.DAGGER, 0, true)));
        }
        Weapon last = new Weapon(Weapon.Kind.DAGGER, 0, true);
        assertFalse(pack.isFull());
        assertNull(pack.get(25));
        assertTrue(pack.canAdd(last));
        assertTrue(pack.add(last));

        assertTrue(pack.isFull());
        assertSame(last, pack.get(Inventory.indexFor('Z')));
        assertEquals('z', Inventory.letterFor(pack.indexOf(last)));
        assertNull(pack.get(26));
        Weapon overflow = new Weapon(Weapon.Kind.DAGGER, 0, true);
        assertFalse(pack.canAdd(overflow));
        assertFalse(pack.add(overflow));
        assertEquals(26, pack.size());
    }

    @Test
    /**
     * Validates that a full inventory merges matching item stacks but rejects adding different kinds or categories of items.
     */
    void fullPackMergesMatchingStacksButRejectsDifferentKindsAndCategories() {
        Inventory pack = new Inventory(1);
        Potion first = new Potion(Potion.Kind.HEALING, 2);
        assertTrue(pack.add(first));
        Potion matching = new Potion(Potion.Kind.HEALING, 3);
        Potion differentKind = new Potion(Potion.Kind.HASTE, 1);
        Scroll differentCategory = new Scroll(Scroll.Kind.DEBUGGING, 1);

        assertTrue(pack.isFull());
        assertTrue(pack.canAdd(matching));
        assertTrue(pack.add(matching));
        assertFalse(pack.canAdd(differentKind));
        assertFalse(pack.add(differentKind));
        assertFalse(pack.canAdd(differentCategory));
        assertFalse(pack.add(differentCategory));
        assertEquals(List.of(first), pack.items());
        assertEquals(5, first.quantity());
    }

    @Test
    /**
     * Checks that partial quantity removal splits items while whole removal removes the item and compacts the inventory slots.
     */
    void partialRemovalPreservesKindAndSlotWhileWholeRemovalCompactsThePack() {
        Inventory pack = new Inventory(2);
        Scroll first = new Scroll(Scroll.Kind.DOCUMENTATION, 3);
        Potion second = new Potion(Potion.Kind.HASTE, 1);
        assertTrue(pack.add(first));
        assertTrue(pack.add(second));

        Scroll split = assertInstanceOf(Scroll.class, pack.remove(first, 2));

        assertNotSame(first, split);
        assertEquals(Scroll.Kind.DOCUMENTATION, split.kind());
        assertEquals(2, split.quantity());
        assertEquals(1, first.quantity());
        assertSame(first, pack.get(0));
        assertSame(second, pack.get(1));
        assertTrue(pack.isFull());

        assertSame(first, pack.removeOne(first));
        assertFalse(pack.contains(first));
        assertSame(second, pack.get(0));
        assertNull(pack.get(1));
        assertTrue(pack.add(split));
        assertSame(split, pack.get(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4})
    /**
     * Confirms that removal with invalid counts throws exceptions and leaves item quantity and slot intact.
     * @param count The quantity attempted to be removed from the item stack.
     */
    void invalidRemovalLeavesQuantityAndSlotUnchanged(int count) {
        Inventory pack = new Inventory(1);
        Potion stack = new Potion(Potion.Kind.HASTE, 3);
        assertTrue(pack.add(stack));

        assertThrows(IllegalArgumentException.class, () -> pack.remove(stack, count));
        assertThrows(IllegalArgumentException.class,
                () -> pack.removeOne(new Potion(Potion.Kind.HASTE, 3)));

        assertSame(stack, pack.get(0));
        assertEquals(3, stack.quantity());
    }
}
