package edu.towson.cosc442.halls7800.quest;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Identification;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.ItemGenerator;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShopTest {

    private final Shop shop = new Shop(new ItemGenerator(), new SplitMixRng(42));
    private final Player player = new Player("Tester", new Position(1, 1));
    private final Inventory pack = player.inventory();
    private final Identification identification = new Identification(new SplitMixRng(43));

    @Test
    /**
     * Verifies that buying armor is rejected when the inventory is full and succeeds after freeing a slot.
     */
    void fullPackRejectsArmorAndAllowsRetryAfterFreeingSlot() {
        fillPack();
        Item armor = stockedArmor();
        int price = Shop.buyPrice(armor);
        player.addGold(price);

        assertRejectedWithoutChanges(armor, "Your pack's full");

        pack.removeOne(pack.get(0));
        assertPurchase(armor, price);
        assertSame(armor, pack.get(pack.capacity() - 1));
    }

    @Test
    /**
     * Checks that attempting to buy a different kind of potion when the pack is full is rejected without identifying the potion.
     */
    void fullPackWithDifferentPotionKindRejectsPurchaseWithoutIdentifyingIt() {
        assertTrue(pack.add(new Potion(Potion.Kind.SHIELDING, 2)));
        fillPack();
        Item healing = stockedHealingPotion();
        player.addGold(Shop.buyPrice(healing));
        assertFalse(identification.isKnown(Potion.Kind.HEALING));

        assertRejectedWithoutChanges(healing, "Your pack's full");
    }

    @Test
    /**
     * Tests that a potion purchase is allowed and merged into an existing stack even when the inventory is full.
     */
    void fullPackCanBuyPotionThatMergesWithMatchingStack() {
        Potion stack = new Potion(Potion.Kind.HEALING, 2);
        assertTrue(pack.add(stack));
        fillPack();
        Item healing = stockedHealingPotion();
        int expectedQuantity = stack.quantity() + healing.quantity();
        int price = Shop.buyPrice(healing);
        player.addGold(price + 1);

        assertPurchase(healing, price);

        assertAll(
                () -> assertEquals(pack.capacity(), pack.items().size()),
                () -> assertSame(stack, pack.get(0)),
                () -> assertEquals(expectedQuantity, stack.quantity()),
                () -> assertTrue(identification.isKnown(Potion.Kind.HEALING)));
    }

    @Test
    /**
     * Confirms that having a free inventory slot and exact gold allows purchasing armor successfully.
     */
    void freeSlotAndExactGoldAllowArmorPurchase() {
        fillPack();
        pack.removeOne(pack.get(0));
        Item armor = stockedArmor();
        int price = Shop.buyPrice(armor);
        player.addGold(price);

        assertPurchase(armor, price);

        assertEquals(0, player.gold());
        assertEquals(pack.capacity(), pack.items().size());
        assertSame(armor, pack.get(pack.capacity() - 1));
    }

    @Test
    /**
     * Ensures a purchase is rejected if the player has one gold less than required, even if there is a free slot.
     */
    void oneGoldShortRejectsPurchaseEvenWithFreeSlot() {
        Item healing = stockedHealingPotion();
        player.addGold(Shop.buyPrice(healing) - 1);
        assertFalse(identification.isKnown(Potion.Kind.HEALING));

        assertRejectedWithoutChanges(healing, "Come back when the purse is heavier");
    }

    /**
     * Fills the player's inventory to its capacity with default weapons.
     */
    private void fillPack() {
        while (pack.items().size() < pack.capacity()) {
            assertTrue(pack.add(new Weapon(Weapon.Kind.DAGGER, 0, true)));
        }
    }

    /**
     * Retrieves the first armor item available in the shop's stock.
     * @return the first armor item from the shop stock
     */
    private Item stockedArmor() {
        return shop.stock().stream().filter(Armor.class::isInstance).findFirst().orElseThrow();
    }

    /**
     * Gets the first healing potion available in the shop's stock.
     * @return the first healing potion from the shop stock
     */
    private Item stockedHealingPotion() {
        return shop.stock().stream()
                .filter(item -> item instanceof Potion potion && potion.kind() == Potion.Kind.HEALING)
                .findFirst().orElseThrow();
    }

    /**
     * Asserts that attempting to buy the specified item fails with the expected message and no game state changes occur.
     * @param item the item attempted to be purchased
     * @param expectedMessage the message expected upon purchase rejection
     */
    private void assertRejectedWithoutChanges(Item item, String expectedMessage) {
        int startingGold = player.gold();
        List<Item> startingPack = List.copyOf(pack.items());
        List<Item> startingStock = List.copyOf(shop.stock());
        List<Item> items = new ArrayList<>(startingPack);
        items.addAll(startingStock);
        List<Integer> startingQuantities = items.stream().map(Item::quantity).toList();
        List<Boolean> startingIdentification = items.stream().map(identification::isIdentified).toList();

        String message = shop.buy(shop.stock().indexOf(item), player, identification);

        assertAll(
                () -> assertTrue(message.contains(expectedMessage), message),
                () -> assertEquals(startingGold, player.gold(), "player gold"),
                () -> assertEquals(startingPack, pack.items(), "inventory contents"),
                () -> assertEquals(startingStock, shop.stock(), "shop stock"),
                () -> assertEquals(startingQuantities, items.stream().map(Item::quantity).toList(), "item quantities"),
                () -> assertEquals(startingIdentification,
                        items.stream().map(identification::isIdentified).toList(), "item identification"));
    }

    /**
     * Asserts that purchasing the specified item at the given price succeeds and updates the game state correctly.
     * @param item the item to be purchased
     * @param price the price at which the item is purchased
     */
    private void assertPurchase(Item item, int price) {
        int startingGold = player.gold();
        List<Item> expectedStock = new ArrayList<>(shop.stock());
        int index = expectedStock.indexOf(item);
        expectedStock.remove(index);

        String message = shop.buy(index, player, identification);

        assertAll(
                () -> assertTrue(message.startsWith("You buy "), message),
                () -> assertEquals(startingGold - price, player.gold()),
                () -> assertEquals(expectedStock, shop.stock()));
    }
}
