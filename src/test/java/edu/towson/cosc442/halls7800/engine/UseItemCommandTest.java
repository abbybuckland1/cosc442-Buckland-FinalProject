package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.EquippableItem;
import edu.towson.cosc442.halls7800.item.Food;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Wand;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UseItemCommandTest {

    private GameSession game;

    @BeforeEach
    /**
     * Initializes the game session with a fixed floor source for testing before each test.
     */
    void setUp() {
        game = new GameSession(7L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
    }

    @Test
    /**
     * Tests that consuming an unknown potion successfully identifies its kind in the game.
     */
    void drinkingAnUnknownPotionIdentifiesIt() {
        Potion potion = new Potion(Potion.Kind.HASTE, 1);
        game.player().inventory().add(potion);
        int slot = game.player().inventory().indexOf(potion);
        assertFalse(game.identification().isKnown(Potion.Kind.HASTE));

        CommandResult result = game.submit(new UseItemCommand(slot));

        assertTrue(result.performed());
        assertTrue(game.identification().isKnown(Potion.Kind.HASTE));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 17, 18})
    /**
     * Verifies that using an invalid inventory slot index does not affect the inventory, equipment, or game time.
     * @param slot The invalid inventory slot index to test.
     */
    void invalidSlotDoesNotChangeInventoryEquipmentOrTime(int slot) {
        Inventory pack = game.player().inventory();
        List<Item> items = List.copyOf(pack.items());
        Weapon weapon = game.player().weapon();
        Armor armor = game.player().wornArmor();

        assertAction(game.submit(new UseItemCommand(slot)), 0, 0, 0);

        assertEquals(items, pack.items());
        assertSame(weapon, game.player().weapon());
        assertSame(armor, game.player().wornArmor());
    }

    @Test
    /**
     * Tests that a key item cannot be consumed and remains in the player's inventory unchanged.
     */
    void vaultKeyCannotBeConsumedDirectly() {
        KeyItem key = carry(new KeyItem(0));

        assertAction(use(key), 0, 0, 0);

        assertTrue(game.player().inventory().contains(key));
        assertEquals(1, key.quantity());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    /**
     * Checks that equippable items can replace current equipment and can be unequipped without being consumed, updating identification and inventory accordingly.
     * @param armor True if the equipment is armor, false if it is a weapon.
     */
    void equipmentCanReplaceAnotherItemAndBeUnequippedWithoutBeingConsumed(boolean armor) {
        EquippableItem original = equipped(armor);
        EquippableItem replacement = carry(equipment(armor, 1));
        int cost = armor ? 200 : 100;

        assertFalse(replacement.isKnown());
        assertAction(use(replacement), cost, 1, cost);
        assertSame(replacement, equipped(armor));
        assertTrue(replacement.isKnown());
        assertFalse(game.player().isEquipped(original));

        assertAction(use(replacement), cost, 2, 2L * cost);
        assertNull(equipped(armor));
        assertTrue(game.player().inventory().contains(original));
        assertTrue(game.player().inventory().contains(replacement));
        assertEquals(1, replacement.quantity());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    /**
     * Verifies that cursed equipment cannot be removed or replaced until a debugging scroll is used, which removes the curse.
     * @param armor True if the equipment is armor, false if it is a weapon.
     */
    void curseBlocksRemovalAndReplacementUntilDebuggingScroll(boolean armor) {
        EquippableItem original = equipped(armor);
        EquippableItem cursed = carry(equipment(armor, -2));
        Scroll scroll = carry(new Scroll(Scroll.Kind.DEBUGGING, 1));
        int equipCost = armor ? 200 : 100;

        assertAction(use(cursed), equipCost, 1, equipCost);
        assertTrue(cursed.isKnown());
        assertTrue(cursed.isCursed());
        assertAction(use(cursed), 0, 1, equipCost);
        assertAction(use(original), 0, 1, equipCost);
        int slot = game.player().inventory().indexOf(cursed);
        assertAction(game.submit(new DropCommand(slot)), 0, 1, equipCost);
        assertSame(cursed, equipped(armor));
        assertTrue(game.player().inventory().contains(cursed));
        assertTrue(game.itemsAt(game.player().position()).isEmpty());

        assertAction(use(scroll), 100, 2, equipCost + 100);
        assertFalse(cursed.isCursed());
        assertSame(cursed, equipped(armor));
        assertFalse(game.player().inventory().contains(scroll));
        assertTrue(game.identification().isKnown(Scroll.Kind.DEBUGGING));
        assertEquals(1, game.stats().scrollsRead());

        assertAction(use(original), equipCost, 3, 2L * equipCost + 100);
        assertSame(original, equipped(armor));
        assertTrue(game.player().inventory().contains(cursed));
    }

    @Test
    /**
     * Tests that a healing potion restores health and cures poison immediately before the turn timer advances.
     */
    void healingPotionHealsAndCuresPoisonBeforeTheTurnTicks() {
        Potion healing = game.player().inventory().ofType(Potion.class).stream()
                .filter(potion -> potion.kind() == Potion.Kind.HEALING).findFirst().orElseThrow();
        int quantity = healing.quantity();
        int maxHp = game.player().maxHp();
        game.player().takeDamage(maxHp - 1);
        game.player().applyEffect(EffectType.POISONED, 3, 3);

        assertAction(use(healing), 100, 1, 100);

        assertEquals(1 + Math.max(10, maxHp / 2), game.player().hp());
        assertFalse(game.player().effects().has(EffectType.POISONED));
        assertEquals(1, game.stats().potionsDrunk());
        if (quantity == 1) {
            assertFalse(game.player().inventory().contains(healing));
        } else {
            assertEquals(quantity - 1, healing.quantity());
            assertTrue(game.player().inventory().contains(healing));
        }
    }

    @Test
    /**
     * Ensures that shielding potions consume one dose at a time and their shielding effects are cumulative.
     */
    void shieldingPotionsConsumeOneDoseAtATimeAndCombineTheirEffect() {
        Potion stack = carry(new Potion(Potion.Kind.SHIELDING, 2));
        int slot = game.player().inventory().indexOf(stack);

        assertAction(use(stack), 100, 1, 100);
        assertSame(stack, game.player().inventory().get(slot));
        assertEquals(1, stack.quantity());
        assertEquals(12, game.player().effects().magnitude(EffectType.SHIELDED));
        assertEquals(24, game.player().effects().remaining(EffectType.SHIELDED));
        assertTrue(game.identification().isKnown(Potion.Kind.SHIELDING));

        assertAction(use(stack), 100, 2, 200);
        assertFalse(game.player().inventory().contains(stack));
        assertEquals(24, game.player().effects().magnitude(EffectType.SHIELDED));
        assertEquals(24, game.player().effects().remaining(EffectType.SHIELDED));
        assertEquals(2, game.stats().potionsDrunk());
    }

    @Test
    /**
     * Confirms that reading a scroll while blinded preserves the scroll in inventory and map exploration until blindness effect ends.
     */
    void blindReadingPreservesScrollAndMapUntilSightReturns() {
        game = new GameSession(7L, new FixedFloorSource().add("Long room",
                "#############", "#@..........#", "#############"), "Tester");
        Position farTile = new Position(11, 1);
        Scroll scroll = carry(new Scroll(Scroll.Kind.DOCUMENTATION, 1));
        game.player().applyEffect(EffectType.BLINDED, 1, 1);
        assertFalse(game.floor().isExplored(farTile));

        assertAction(use(scroll), 0, 0, 0);
        assertTrue(game.player().inventory().contains(scroll));
        assertFalse(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));
        assertEquals(1, game.player().effects().remaining(EffectType.BLINDED));
        assertEquals(0, game.stats().scrollsRead());
        assertFalse(game.floor().isExplored(farTile));

        assertAction(game.submit(new WaitCommand()), 100, 1, 100);
        assertAction(use(scroll), 100, 2, 200);
        assertFalse(game.player().inventory().contains(scroll));
        assertTrue(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));
        assertTrue(game.floor().isExplored(farTile));
        assertFalse(game.floor().isVisible(farTile));
        assertEquals(1, game.stats().scrollsRead());
    }

    @Test
    /**
     * Tests that consuming food consumes one serving, heals the player, and caps satiety before hunger effects apply.
     */
    void foodConsumesOneServingHealsAndCapsSatietyBeforeHungerTicks() {
        Inventory pack = game.player().inventory();
        Food food = pack.ofType(Food.class).stream()
                .filter(item -> item.kind() == Food.Kind.ENERGY_BAR).findFirst().orElseThrow();
        assertTrue(pack.add(new Food(Food.Kind.ENERGY_BAR, 1)));
        assertEquals(2, food.quantity());
        int hp = game.player().hp();
        game.player().takeDamage(5);
        game.player().eat(1);

        assertAction(use(food), 100, 1, 100);

        assertEquals(hp - 3, game.player().hp());
        assertEquals(1999, game.player().satiety());
        assertTrue(game.player().inventory().contains(food));
        assertEquals(1, food.quantity());
    }

    @Test
    /**
     * Verifies that using a wand without a valid target retains its charge and that using it with a valid target consumes a charge without consuming the wand.
     */
    void wandWithoutATargetKeepsChargeThenValidTargetUsesChargeWithoutConsumingWand() {
        Wand wand = carry(new Wand(Wand.Kind.THROTTLING, 1));

        assertAction(use(wand), 0, 0, 0);
        assertEquals(1, wand.charges());

        Monster target = new Monster(MonsterType.TRAINING_DUMMY, new Position(3, 1), false);
        game.addMonster(target);
        game.scheduler().reschedule(target, 200);
        assertAction(use(wand), 100, 1, 100);
        assertEquals(0, wand.charges());
        assertTrue(game.player().inventory().contains(wand));
        assertEquals(8, target.effects().remaining(EffectType.SLOWED));
        assertEquals(10, target.hp());
    }

    @Test
    /**
     * Ensures that when the inventory is full, pickups of new items are rejected, but stacks of matching ground items are transferred into inventory.
     */
    void fullPackRejectsNewPickupButTransfersMatchingGroundStack() {
        Inventory pack = game.player().inventory();
        Potion stack = carry(new Potion(Potion.Kind.SHIELDING, 2));
        while (!pack.isFull()) {
            carry(new Weapon(Weapon.Kind.DAGGER, 0, true));
        }
        Position playerPosition = game.player().position();
        Potion different = new Potion(Potion.Kind.HASTE, 1);
        game.placeItem(playerPosition, different);

        assertAction(game.submit(new PickUpCommand()), 0, 0, 0);
        assertEquals(List.of(different), game.itemsAt(playerPosition));
        assertFalse(pack.contains(different));
        assertEquals(2, stack.quantity());

        game.placeItem(playerPosition, new Potion(Potion.Kind.SHIELDING, 3));
        assertAction(game.submit(new PickUpCommand()), 100, 1, 100);
        assertEquals(5, stack.quantity());
        assertEquals(pack.capacity(), pack.size());
        assertEquals(List.of(different), game.itemsAt(playerPosition));
    }

    /**
     * Adds an item to the player's inventory and verifies it was added and contained.
     * @param item The item to be added to inventory.
     * @return The same item instance after being added to inventory.
     */
    private <T extends Item> T carry(T item) {
        assertTrue(game.player().inventory().add(item));
        assertTrue(game.player().inventory().contains(item));
        return item;
    }

    /**
     * Submits a use item command for the given item from the player's inventory and returns the command result.
     * @param item The item to be used from inventory.
     * @return The result of submitting the use item command for the specified item.
     */
    private CommandResult use(Item item) {
        int slot = game.player().inventory().indexOf(item);
        assertTrue(slot >= 0);
        return game.submit(new UseItemCommand(slot));
    }

    /**
     * Retrieves the currently equipped armor or weapon depending on the parameter.
     * @param armor True to get currently worn armor, false to get currently equipped weapon.
     * @return The equippable item currently equipped (armor or weapon).
     */
    private EquippableItem equipped(boolean armor) {
        return armor ? game.player().wornArmor() : game.player().weapon();
    }

    /**
     * Creates a new equippable item as armor or weapon with a specified upgrade level.
     * @param armor True to create armor, false to create a weapon.
     * @param upgrade The upgrade level of the equipment, positive or negative.
     * @return A new instance of the specified equippable item with given upgrade level.
     */
    private EquippableItem equipment(boolean armor, int upgrade) {
        return armor ? new Armor(Armor.Kind.CHAIN_MAIL, upgrade, false)
                : new Weapon(Weapon.Kind.SPEAR, upgrade, false);
    }

    /**
     * Asserts that the provided command result matches expected cost, turn count, and game tick values.
     * @param result The command result to assert.
     * @param cost Expected time cost of the action.
     * @param turn Expected current game turn after action.
     * @param tick Expected current game tick time after action.
     */
    private void assertAction(CommandResult result, int cost, int turn, long tick) {
        assertEquals(cost > 0, result.performed(), result::message);
        assertEquals(cost, result.timeCost());
        assertEquals(turn, game.turn());
        assertEquals(tick, game.scheduler().now());
        assertEquals(tick, game.player().nextTurn());
    }
}
