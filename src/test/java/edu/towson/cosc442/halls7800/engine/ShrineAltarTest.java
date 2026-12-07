package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.quest.Quest;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShrineAltarTest {
    private static final Position ALTAR = new Position(1, 1);
    private static final Position OTHER_ALTAR = new Position(2, 1);

    @Test
    /**
     * Verifies that shrines appear and function with charges only on floors with depths from one through nine.
     */
    void onlyDepthsOneThroughNineHaveShrines() {
        for (int depth = 0; depth <= 10; depth++) {
            // Arrange
            GameSession game = gameAt(depth);
            Weapon dagger = new Weapon(Weapon.Kind.DAGGER, 1, false);

            // Act
            String before = look(game);
            CommandResult result = drop(game, dagger);

            // Assert
            assertTrue(result.performed());
            assertSame(dagger, game.itemsAt(ALTAR).get(0));
            if (depth == 0 || depth == 10) {
                assertFalse(before.contains("charges"));
                assertFalse(dagger.isKnown());
                assertEquals("You drop a dagger.", result.message());
            } else {
                assertTrue(before.contains("3 charges"));
                assertTrue(dagger.isKnown());
                assertTrue(look(game).contains("2 charges"));
            }
        }
    }

    @Test
    /**
     * Tests that dropping armor identifies it and dropping potions identifies the whole potion kind using one charge each.
     */
    void identifiesArmorAndWholePotionKindForOneChargeEach() {
        // Arrange
        GameSession game = gameAt(1);
        Armor armor = new Armor(Armor.Kind.LEATHER, 2, false);
        Potion potions = new Potion(Potion.Kind.POISON, 3);

        // Act
        CommandResult armorDrop = drop(game, armor);
        String afterArmor = look(game);
        CommandResult potionDrop = drop(game, potions);

        // Assert
        assertTrue(armor.isKnown());
        assertTrue(armorDrop.message().contains("+2"));
        assertTrue(armorDrop.message().contains("not cursed"));
        assertTrue(afterArmor.contains("2 charges"));
        assertTrue(potionDrop.message().contains("poison"));
        assertTrue(game.identification().isIdentified(new Potion(Potion.Kind.POISON, 1)));
        assertEquals(3, game.itemsAt(ALTAR).get(1).quantity());
        assertTrue(look(game).contains("1 charge"));
    }

    @Test
    /**
     * Checks that removing a known cursed weapon requires two charges and that one charge is not enough to cleanse it.
     */
    void knownCurseCostsTwoAndOneChargeIsInsufficient() {
        // Arrange
        GameSession game = gameAt(1);
        Weapon first = new Weapon(Weapon.Kind.DAGGER, -2, true);
        Weapon second = new Weapon(Weapon.Kind.DAGGER, -1, true);

        // Act
        CommandResult cleansed = drop(game, first);
        CommandResult ordinaryDrop = drop(game, second);

        // Assert
        assertEquals(0, first.upgrade());
        assertTrue(cleansed.message().contains("+0"));
        assertEquals(-1, second.upgrade());
        assertEquals("You drop a -1 dagger.", ordinaryDrop.message());
        assertTrue(look(game).contains("1 charge"));
    }

    @Test
    /**
     * Confirms that an unknown curse on a weapon is revealed upon first drop and removed upon dropping the weapon a second time.
     */
    void unknownCurseIsRevealedOnFirstDropAndLiftedOnSecond() {
        // Arrange
        GameSession game = gameAt(1);
        Weapon dagger = new Weapon(Weapon.Kind.DAGGER, -2, false);

        // Act
        CommandResult first = drop(game, dagger);
        int revealedLevel = dagger.upgrade();
        boolean revealed = dagger.isKnown();
        String afterFirst = look(game);
        game.submit(new PickUpCommand());
        game.submit(new DropCommand(game.player().inventory().items().indexOf(dagger)));

        // Assert
        assertTrue(revealed);
        assertEquals(-2, revealedLevel);
        assertTrue(first.message().contains("-2"));
        assertTrue(first.message().contains("is cursed"));
        assertTrue(afterFirst.contains("2 charges"));
        assertEquals(0, dagger.upgrade());
        assertTrue(look(game).contains("dormant"));
    }

    @Test
    /**
     * Validates that an equipped cursed weapon cannot be dropped even at an altar with charges.
     */
    void equippedCursedWeaponStillCannotBeDropped() {
        // Arrange
        GameSession game = gameAt(1);
        Weapon dagger = new Weapon(Weapon.Kind.DAGGER, -1, true);
        game.player().inventory().add(dagger);
        game.player().setWeapon(dagger);

        // Act
        CommandResult result = game.submit(new DropCommand(game.player().inventory().items().indexOf(dagger)));

        // Assert
        assertFalse(result.performed());
        assertSame(dagger, game.player().weapon());
        assertTrue(game.itemsAt(ALTAR).isEmpty());
        assertTrue(look(game).contains("3 charges"));
    }

    @Test
    /**
     * Checks that dropping ordinary items and handling gold does not consume altar charges.
     */
    void ordinaryDropsAndGoldUseNoCharges() {
        // Arrange
        GameSession game = gameAt(1);
        Weapon dagger = new Weapon(Weapon.Kind.DAGGER, 0, true);
        QuestItem page = new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1);

        // Act
        CommandResult weaponDrop = drop(game, dagger);
        CommandResult questDrop = drop(game, page);
        game.placeItem(ALTAR, new Gold(5));
        CommandResult goldPickup = game.submit(new PickUpCommand());

        // Assert
        assertEquals(List.of(dagger, page), game.itemsAt(ALTAR));
        assertEquals("You drop a +0 dagger.", weaponDrop.message());
        assertEquals("You drop a torn requirements page.", questDrop.message());
        assertEquals(game.player().actionCost(), questDrop.timeCost());
        assertEquals("You pick up 5 gold.", goldPickup.message());
        assertTrue(look(game).contains("3 charges"));
    }

    @Test
    /**
     * Verifies that dropping items on a dormant altar does not cause item identification or consume charges.
     */
    void dormantAltarDoesNotIdentifyItems() {
        // Arrange
        GameSession game = gameAt(1);
        drop(game, new Weapon(Weapon.Kind.DAGGER, -1, true));
        drop(game, new Weapon(Weapon.Kind.DAGGER, 1, false));
        Potion potion = new Potion(Potion.Kind.POISON, 1);
        String normalMessage = "You drop " + game.describe(potion) + ".";

        // Act
        CommandResult result = drop(game, potion);

        // Assert
        assertEquals(normalMessage, result.message());
        assertSame(potion, game.itemsAt(ALTAR).get(2));
        assertFalse(game.identification().isKnown(potion.kind()));
        assertTrue(look(game).contains("dormant"));
    }

    @Test
    /**
     * Ensures altar charges are tied to one tile on a specific floor and that looking at the altar does not consume a turn.
     */
    void chargesBelongToOneTileOnOneFloorAndLookTakesNoTurn() {
        // Arrange
        GameSession game = gameAt(1);
        drop(game, new Weapon(Weapon.Kind.DAGGER, 1, false));

        // Act
        game.changeFloor(2);
        game.floor().setTerrain(ALTAR, Terrain.ALTAR);
        String otherFloor = look(game);
        game.changeFloor(1);
        int turn = game.turn();
        List<String> recording = List.copyOf(game.recording());
        String usedAltar = look(game);
        String unusedAltar = Examiner.describe(game, OTHER_ALTAR);

        // Assert
        assertTrue(otherFloor.contains("3 charges"));
        assertTrue(usedAltar.contains("2 charges"));
        assertTrue(unusedAltar.contains("3 charges"));
        assertEquals(turn, game.turn());
        assertEquals(recording, game.recording());
    }

    @Test
    /**
     * Tests that dropping a shrine scroll counts once toward the lost in translation quest progress.
     */
    void shrineScrollCountsOnceTowardLostInTranslation() {
        // Arrange
        GameSession game = gameAt(1);
        Quest quest = game.quests().get(Quest.Id.TRANSLATION);
        quest.start();
        Scroll.Kind[] kinds = Scroll.Kind.values();
        for (int i = 0; i < 4; i++) {
            game.identification().learn(kinds[i]);
        }
        Scroll scroll = new Scroll(kinds[4], 1);

        // Act
        CommandResult first = drop(game, scroll);
        int progress = quest.progress();
        game.submit(new PickUpCommand());
        game.submit(new DropCommand(game.player().inventory().items().indexOf(scroll)));

        // Assert
        assertTrue(first.message().contains(scroll.kind().displayName()));
        assertTrue(game.identification().isIdentified(new Scroll(scroll.kind(), 1)));
        assertEquals(5, progress);
        assertEquals(5, quest.progress());
        assertEquals(Quest.State.READY, quest.state());
        assertTrue(look(game).contains("2 charges"));
    }

    @Test
    /**
     * Checks that dropping a potion on an existing stack identifies its kind and increases the stack quantity correctly.
     */
    void identifiesPotionWhenDropMergesWithExistingStack() {
        // Arrange
        GameSession game = gameAt(1);
        Potion onFloor = new Potion(Potion.Kind.POISON, 2);
        Potion inPack = new Potion(Potion.Kind.POISON, 3);
        game.placeItem(ALTAR, onFloor);
        assertFalse(game.identification().isKnown(Potion.Kind.POISON));

        // Act
        CommandResult result = drop(game, inPack);

        // Assert
        assertTrue(result.performed());
        assertTrue(result.message().contains("poison"));
        assertTrue(game.identification().isIdentified(onFloor));
        assertEquals(List.of(onFloor), game.itemsAt(ALTAR));
        assertEquals(5, onFloor.quantity());
        assertEquals(-1, game.player().inventory().items().indexOf(inPack));
        assertTrue(look(game).contains("2 charges"));
    }

    @Test
    /**
     * Tests that dropping cursed armor with a known curse removes the curse using two altar charges.
     */
    void removesKnownCurseFromArmorForTwoCharges() {
        // Arrange
        GameSession game = gameAt(1);
        Armor armor = new Armor(Armor.Kind.LEATHER, -2, true);

        // Act
        CommandResult result = drop(game, armor);

        // Assert
        assertTrue(result.performed());
        assertTrue(result.message().contains("+0 leather armor"));
        assertSame(armor, game.itemsAt(ALTAR).get(0));
        assertEquals(0, armor.upgrade());
        assertFalse(armor.isCursed());
        assertTrue(armor.isKnown());
        assertTrue(look(game).contains("1 charge"));
    }

    @Test
    /**
     * Ensures that attempting to drop an item from an invalid inventory slot leaves altar charges and inventory unchanged.
     */
    void invalidDropSlotLeavesShrineChargesAndInventoryAlone() {
        // Arrange
        GameSession game = gameAt(1);
        List<Item> pack = List.copyOf(game.player().inventory().items());
        int turn = game.turn();

        // Act
        CommandResult negativeSlot = game.submit(new DropCommand(-1));
        CommandResult missingSlot = game.submit(new DropCommand(pack.size()));

        // Assert
        assertFalse(negativeSlot.performed());
        assertFalse(missingSlot.performed());
        assertEquals("You don't have that item.", negativeSlot.message());
        assertEquals(negativeSlot.message(), missingSlot.message());
        assertEquals(pack, game.player().inventory().items());
        assertTrue(game.itemsAt(ALTAR).isEmpty());
        assertEquals(turn, game.turn());
        assertTrue(look(game).contains("3 charges"));
    }

    /**
     * Creates and returns a game session positioned at the given depth with an altar placed on the floor.
     * @param depth The floor depth to initialize the game session at.
     * @return A game session initialized at the specified floor with an altar placed at a fixed location.
     */
    private GameSession gameAt(int depth) {
        FixedFloorSource source = new FixedFloorSource();
        for (int i = 0; i <= 10; i++) {
            source.add("Test floor", "#####", "#@_.#", "#####");
        }
        GameSession game = new GameSession(1L, source, "Tester");
        game.changeFloor(depth);
        game.floor().setTerrain(ALTAR, Terrain.ALTAR);
        game.refreshVisibility();
        return game;
    }

    /**
     * Adds the specified item to the player's inventory and submits a drop command for that item at the altar position.
     * @param game The current game session instance.
     * @param item The item to be dropped from inventory.
     * @return The result of the drop command submission.
     */
    private CommandResult drop(GameSession game, Item item) {
        assertTrue(game.player().inventory().add(item));
        return game.submit(new DropCommand(game.player().inventory().items().indexOf(item)));
    }

    /**
     * Returns a description string of the altar tile from the perspective of the game session.
     * @param game The game session whose altar tile is described.
     * @return A string describing the altar and its current status, including remaining charges if present.
     */
    private String look(GameSession game) {
        return Examiner.describe(game, ALTAR);
    }
}
