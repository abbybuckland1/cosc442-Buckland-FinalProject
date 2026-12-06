package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.CompanionAi;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.quest.Quest;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class GameSessionMovementTest {
    private static final Position START = new Position(1, 1);
    private static final Position EAST = new Position(2, 1);
    private static final Position SOUTH = new Position(1, 2);
    private static final Position SOUTH_EAST = new Position(2, 2);

    @ParameterizedTest
    @EnumSource(value = Terrain.class, names = {"WALL", "PILLAR", "CHASM", "SECRET_DOOR"})
    /**
     * Verifies that moving into blocked terrain does not change the player's position, time, or the terrain tile.
     * @param terrain The type of blocked terrain to test.
     */
    void blockedTerrainPreservesPositionTimeAndTile(Terrain terrain) {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, terrain);
        List<Long> actorTurns = watchActor(game, 1);
        assertAction(game, move(game, Direction.EAST), START, 0, 0, 0);
        assertEquals(terrain, game.floor().terrainAt(EAST));
        assertTrue(actorTurns.isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"1,0,NORTH", "4,1,EAST", "2,3,SOUTH", "0,2,WEST", "0,0,NORTH_WEST"})
    /**
     * Checks that moves beyond the boundaries of the floor are rejected and do not change player state.
     * @param x X coordinate of the starting position at the edge.
     * @param y Y coordinate of the starting position at the edge.
     * @param direction The direction of the attempted move beyond the edge.
     */
    void rejectsStepsBeyondPassableEdgesAndCorners(int x, int y, Direction direction) {
        GameSession game = openRoom();
        Position edge = new Position(x, y);
        game.player().setPosition(edge);

        assertAction(game, move(game, direction), edge, 0, 0, 0);
    }

    @ParameterizedTest
    @CsvSource({"FLOOR,FLOOR,true", "WALL,FLOOR,false", "FLOOR,PILLAR,false",
        "WALL,PILLAR,false", "CHASM,FLOOR,true"})
    /**
     * Tests that diagonal movement considers the terrain of adjacent horizontal and vertical flanks and distinguishes between allowed and disallowed moves.
     * @param horizontal Terrain type adjacent horizontally.
     * @param vertical Terrain type adjacent vertically.
     * @param allowed Indicates if the diagonal movement is allowed based on flank terrains.
     */
    void diagonalUsesBothFlanksAndDistinguishesSolidFromImpassable(
            Terrain horizontal, Terrain vertical, boolean allowed) {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, horizontal);
        game.floor().setTerrain(SOUTH, vertical);
        int cost = allowed ? 100 : 0;

        assertAction(game, move(game, Direction.SOUTH_EAST), allowed ? SOUTH_EAST : START,
                cost, allowed ? 1 : 0, cost);
    }

    @Test
    /**
     * Verifies that opening a closed door and entering through it are two separate actions, consuming time and turns independently.
     */
    void openingAndEnteringDoorSpendSeparateActions() {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, Terrain.DOOR_CLOSED);
        List<Long> actorTurns = watchActor(game, 50);
        List<GameEvent> doorEvents = watchDoorChanges(game);

        assertAction(game, move(game, Direction.EAST), START, 100, 1, 100);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        assertEquals(List.of(50L), actorTurns);

        assertAction(game, move(game, Direction.EAST), EAST, 100, 2, 200);
        assertEquals(List.of(50L, 150L), actorTurns);
        assertEquals(List.of(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, EAST, 0)), doorEvents);
    }

    @ParameterizedTest
    @EnumSource(value = Terrain.class, names = {"DOOR_CLOSED", "DOOR_OPEN"})
    /**
     * Ensures diagonal movement cannot be used to enter a tile containing a door, whether open or closed.
     * @param door The door terrain (closed or open) at the diagonal target position.
     */
    void diagonalCannotEnterDoorway(Terrain door) {
        GameSession game = openRoom();
        game.floor().setTerrain(SOUTH_EAST, door);

        assertAction(game, move(game, Direction.SOUTH_EAST), START, 0, 0, 0);
        assertEquals(door, game.floor().terrainAt(SOUTH_EAST));
    }

    @Test
    /**
     * Checks that a player standing in an open doorway must leave it by moving orthogonally rather than diagonally.
     */
    void playerMustLeaveAnOpenDoorwayOrthogonally() {
        GameSession game = openRoom();
        game.floor().setTerrain(START, Terrain.DOOR_OPEN);

        assertAction(game, move(game, Direction.SOUTH_EAST), START, 0, 0, 0);
        assertAction(game, move(game, Direction.SOUTH), SOUTH, 100, 1, 100);
    }

    @ParameterizedTest
    @CsvSource({"false,false,false", "true,false,false", "false,true,false",
        "false,false,true", "false,true,true"})
    /**
     * Tests that the vault unlock logic prefers using a matching key over a master key and does not consume incorrect keys.
     * @param wrongKey Whether the player's inventory contains a wrong key.
     * @param matchingKey Whether the player's inventory contains the matching key for the vault.
     * @param masterKey Whether the player's inventory contains a master key.
     */
    void vaultUsesMatchingKeyBeforeMasterAndKeepsWrongKey(
            boolean wrongKey, boolean matchingKey, boolean masterKey) {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, Terrain.DOOR_LOCKED);
        Quest vaultQuest = game.quests().get(Quest.Id.SECURE_VAULTS);
        vaultQuest.start();
        List<GameEvent> doorEvents = watchDoorChanges(game);
        if (wrongKey) {
            assertTrue(game.player().inventory().add(new KeyItem(1)));
        }
        if (masterKey) {
            assertTrue(game.player().inventory().add(new KeyItem(KeyItem.MASTER)));
        }
        if (matchingKey) {
            assertTrue(game.player().inventory().add(new KeyItem(0)));
        }

        boolean unlocked = matchingKey || masterKey;
        int cost = unlocked ? 100 : 0;
        assertAction(game, move(game, Direction.EAST), START, cost, unlocked ? 1 : 0, cost);
        assertEquals(unlocked ? Terrain.DOOR_OPEN : Terrain.DOOR_LOCKED, game.floor().terrainAt(EAST));
        List<Integer> remainingKeys = game.player().inventory().ofType(KeyItem.class).stream()
                .map(KeyItem::depth).toList();
        List<Integer> expectedKeys = new ArrayList<>();
        if (wrongKey) {
            expectedKeys.add(1);
        }
        if (masterKey) {
            expectedKeys.add(KeyItem.MASTER);
        }
        assertEquals(expectedKeys, remainingKeys);
        assertEquals(unlocked ? 1 : 0, vaultQuest.progress());
        assertEquals(unlocked ? List.of(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, EAST, 0))
                : List.of(), doorEvents);
    }


    @Test
    void diagonalAttemptKeepsVaultLocked() {
        // Arrange
        GameSession game = openRoom();
        game.floor().setTerrain(SOUTH_EAST, Terrain.DOOR_LOCKED);
        KeyItem key = new KeyItem(0);
        assertTrue(game.player().inventory().add(key));
        Quest vaultQuest = game.quests().get(Quest.Id.SECURE_VAULTS);
        vaultQuest.start();
        List<GameEvent> doorEvents = watchDoorChanges(game);

        // Act
        CommandResult result = move(game, Direction.SOUTH_EAST);

        // Assert
        assertEquals(Terrain.DOOR_LOCKED, game.floor().terrainAt(SOUTH_EAST));
        assertAction(game, result, START, 0, 0, 0);
        assertEquals(List.of(key), game.player().inventory().ofType(KeyItem.class));
        assertEquals(0, vaultQuest.progress());
        assertTrue(doorEvents.isEmpty());
    }

    @Test
    void wallBlocksDiagonalNpcInteraction() {
        // Arrange
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, Terrain.WALL);
        Npc sign = new Npc(Npc.Role.SIGN, SOUTH_EAST, "Read this sign.");
        game.contents().addNpc(sign);
        List<GameEvent> talkEvents = watchTalkEvents(game);

        // Act
        CommandResult result = move(game, Direction.SOUTH_EAST);

        // Assert
        assertTrue(talkEvents.isEmpty(), "A blocked move should not trigger a conversation.");
        assertAction(game, result, START, 0, 0, 0);
        assertFalse(sign.text().equals(result.message()));
    }

    @Test
    void sideAdjacentNpcInteractionWorks() {
        // Arrange
        GameSession game = openRoom();
        Npc sign = new Npc(Npc.Role.SIGN, EAST, "Read this sign.");
        game.contents().addNpc(sign);
        List<GameEvent> talkEvents = watchTalkEvents(game);

        // Act
        CommandResult result = move(game, Direction.EAST);

        // Assert
        assertAction(game, result, START, 100, 1, 100);
        assertEquals(sign.text(), result.message());
        assertEquals(List.of(new GameEvent(GameEvent.Type.TALKED, sign.name(), EAST, 0)), talkEvents);
    }

    @Test
    void clearDiagonalNpcInteractionWorks() {
        // Arrange
        GameSession game = openRoom();
        Npc sign = new Npc(Npc.Role.SIGN, SOUTH_EAST, "Read this sign.");
        game.contents().addNpc(sign);
        List<GameEvent> talkEvents = watchTalkEvents(game);

        // Act
        CommandResult result = move(game, Direction.SOUTH_EAST);

        // Assert
        assertAction(game, result, START, 100, 1, 100);
        assertEquals(sign.text(), result.message());
        assertEquals(List.of(new GameEvent(GameEvent.Type.TALKED, sign.name(), SOUTH_EAST, 0)), talkEvents);
    }

    @Test
    void confusedStumbleIntoNpcSpendsTurnWithoutMovingOrTalking() {
        // Arrange
        GameSession game = openRoom();
        game.contents().addNpc(new Npc(Npc.Role.SIGN, EAST, "Read this sign."));
        game.player().effects().apply(EffectType.CONFUSED, 2, 1);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(0, Direction.EAST.ordinal()));
        List<GameEvent> talkEvents = watchTalkEvents(game);

        // Act
        CommandResult result = move(game, Direction.SOUTH);

        // Assert
        assertAction(game, result, START, 100, 1, 100);
        assertEquals("You stumble about in confusion.", result.message());
        assertTrue(talkEvents.isEmpty());
    }

    @Test
    void confusedStumbleOntoEmptyTileMovesPlayer() {
        // Arrange
        GameSession game = openRoom();
        game.player().effects().apply(EffectType.CONFUSED, 2, 1);
        game.setRng(RandomStream.EFFECTS, new ScriptedRng(0, Direction.EAST.ordinal()));

        // Act
        CommandResult result = move(game, Direction.SOUTH);

        // Assert
        assertAction(game, result, EAST, 100, 1, 100);
    }

    @ParameterizedTest
    @CsvSource({"FLOOR,false,100", "WATER,false,150", "FLOOR,true,50", "WATER,true,100"})
    /**
     * Validates that moving into water terrain applies extra cost and that haste effects modify movement ticks while affecting other actors' turns.
     * @param terrain The terrain type of the destination tile.
     * @param hasted Indicates if the player has the haste effect active.
     * @param expectedTicks The expected time cost in ticks for the move.
     */
    void waterSurchargeAndHasteAffectWhenOtherActorsCanAct(
            Terrain terrain, boolean hasted, int expectedTicks) {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, terrain);
        if (hasted) {
            game.player().effects().apply(EffectType.HASTED, 4, 1);
        }
        boolean water = terrain == Terrain.WATER;
        if (water) {
            game.player().effects().apply(EffectType.BURNING, 4, 1);
        }
        int actorTick = hasted ? 75 : 125;
        List<Long> actorTurns = watchActor(game, actorTick);

        assertAction(game, move(game, Direction.EAST), EAST, expectedTicks, 1, expectedTicks);
        assertEquals(expectedTicks > actorTick ? List.of((long) actorTick) : List.of(), actorTurns);
        assertEquals(water, game.player().effects().has(EffectType.WET));
        assertFalse(game.player().effects().has(EffectType.BURNING));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    /**
     * Tests that swapping position with a companion diagonally respects blocking terrain on adjacent flanks.
     * @param blocked Indicates if one flank adjacent to the diagonal move is blocked.
     */
    void companionSwapRespectsDiagonalCorner(boolean blocked) {
        GameSession game = openRoom();
        assertTrue(game.recruitCompanion());
        Companion companion = game.companion();
        companion.setPosition(SOUTH_EAST);
        if (blocked) {
            game.floor().setTerrain(EAST, Terrain.WALL);
        }

        int cost = blocked ? 0 : 100;
        assertAction(game, move(game, Direction.SOUTH_EAST), blocked ? START : SOUTH_EAST,
                cost, blocked ? 0 : 1, cost);
        assertEquals(blocked ? SOUTH_EAST : START, companion.position());
        assertTrue(game.scheduler().contains(companion));
    }

    @Test
    /**
     * Ensures that stepping onto stairs does not change floors until a stair command is issued, and returning uses the original exit position.
     */
    void steppingOntoStairsStaysOnFloorUntilStairCommandAndReturnUsesExit() {
        Monster hubMonster = burningDummyAt(new Position(5, 1));
        Monster belowMonster = burningDummyAt(new Position(5, 1));
        FixedFloorSource source = new FixedFloorSource() {
            @Override
            public FloorContents populate(Floor floor) {
                FloorContents contents = new FloorContents();
                contents.addMonster(floor.depth() == 0 ? hubMonster : belowMonster);
                return contents;
            }
        };
        source.add("Hub", "#######", "#@>.#.#", "#######")
                .add("Below", "#######", "#<..#.#", "#######");
        GameSession game = new GameSession(1L, source, "Tester");
        Floor hub = game.floor();
        assertTrue(game.recruitCompanion());
        Companion companion = game.companion();
        List<Long> oldFloorActor = watchActor(game, 120);
        companion.setPosition(new Position(3, 1));

        assertAction(game, move(game, Direction.EAST), EAST, 100, 1, 100);
        assertSame(hub, game.floor());
        assertEquals(Terrain.STAIRS_DOWN, game.floor().terrainAt(EAST));
        assertEquals(9, hubMonster.hp());
        assertEquals(10, belowMonster.hp());

        assertAction(game, game.submit(StairsCommand.descend()), START, 100, 2, 200);
        assertEquals(1, game.depth());
        assertFalse(game.scheduler().contains(hubMonster));
        assertTrue(game.scheduler().contains(belowMonster));
        assertEquals(9, belowMonster.hp());
        assertEquals(9, hubMonster.hp());
        assertTrue(oldFloorActor.isEmpty());
        assertCompanionOnCurrentFloor(game, companion);

        assertAction(game, game.submit(StairsCommand.ascend()), EAST, 100, 3, 300);
        assertSame(hub, game.floor());
        assertTrue(game.scheduler().contains(hubMonster));
        assertFalse(game.scheduler().contains(belowMonster));
        assertEquals(8, hubMonster.hp());
        assertEquals(9, belowMonster.hp());
        assertTrue(oldFloorActor.isEmpty());
        assertCompanionOnCurrentFloor(game, companion);
    }

    @Test
    void companionOneTurnStunBlocksMovementUntilItExpires() {
        // Arrange
        GameSession game = new GameSession(1L, new FixedFloorSource().add("Corridor", "######", "#@...#", "######"), "Tester");
        assertTrue(game.recruitCompanion());
        Companion companion = game.companion();
        companion.setPosition(new Position(4, 1));
        Position start = companion.position();
        companion.effects().apply(EffectType.STUNNED, 1, 1);

        // Act
        int firstTurnCost = CompanionAi.takeTurn(companion, game);

        // Assert
        assertEquals(start, companion.position());
        assertEquals(0, companion.effects().remaining(EffectType.STUNNED));
        assertEquals(100, firstTurnCost);

        // Act
        int recoveryTurnCost = CompanionAi.takeTurn(companion, game);

        // Assert
        assertEquals(new Position(3, 1), companion.position());
        assertEquals(100, recoveryTurnCost);
    }

    @Test
    void companionTwoTurnStunBlocksMovementUntilItExpires() {
        // Arrange
        GameSession game = new GameSession(1L, new FixedFloorSource().add("Corridor", "######", "#@...#", "######"), "Tester");
        assertTrue(game.recruitCompanion());
        Companion companion = game.companion();
        companion.setPosition(new Position(4, 1));
        Position start = companion.position();
        companion.effects().apply(EffectType.STUNNED, 2, 1);

        // Act
        int firstTurnCost = CompanionAi.takeTurn(companion, game);

        // Assert
        assertEquals(start, companion.position());
        assertEquals(1, companion.effects().remaining(EffectType.STUNNED));
        assertEquals(100, firstTurnCost);

        // Act
        int secondTurnCost = CompanionAi.takeTurn(companion, game);

        // Assert
        assertEquals(start, companion.position());
        assertEquals(0, companion.effects().remaining(EffectType.STUNNED));
        assertEquals(100, secondTurnCost);

        // Act
        int recoveryTurnCost = CompanionAi.takeTurn(companion, game);

        // Assert
        assertEquals(new Position(3, 1), companion.position());
        assertEquals(100, recoveryTurnCost);
    }

    @Test
    /**
     * Checks that when stunned, the player spends time and ticks effects without changing position, but can perform subsequent moves properly.
     */
    void stunnedMovementSpendsTimeAndTicksEffectsWithoutMoving() {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, Terrain.DOOR_CLOSED);
        game.player().effects().apply(EffectType.STUNNED, 1, 1);
        List<Long> actorTurns = watchActor(game, 50);
        List<GameEvent> doorEvents = watchDoorChanges(game);

        assertAction(game, move(game, Direction.EAST), START, 100, 1, 100);
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(EAST));
        assertEquals(List.of(50L), actorTurns);
        assertFalse(game.player().effects().has(EffectType.STUNNED));
        assertEquals(List.of("W"), game.recording());

        assertAction(game, move(game, Direction.EAST), START, 100, 2, 200);
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(EAST));
        assertEquals(List.of("W", "M:EAST"), game.recording());
    }

    @ParameterizedTest
    @EnumSource(value = GamePhase.class, names = {"DEAD", "VICTORY"})
    /**
     * Verifies that commands issued after the game has ended do not modify time, position, terrain, or recordings.
     * @param outcome The game phase marking the game as ended (e.g., DEAD or VICTORY).
     */
    void commandsAfterGameEndsPreserveTimePositionTerrainAndRecording(GamePhase outcome) {
        GameSession game = openRoom();
        assertAction(game, move(game, Direction.EAST), EAST, 100, 1, 100);
        Position door = new Position(3, 1);
        game.floor().setTerrain(door, Terrain.DOOR_CLOSED);
        List<Long> actorTurns = watchActor(game, 1);
        List<String> recording = List.copyOf(game.recording());
        game.endGame(outcome, "Run ended");

        assertAction(game, move(game, Direction.EAST), EAST, 0, 1, 100);
        assertEquals(outcome, game.phase());
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(door));
        assertEquals(recording, game.recording());
        assertTrue(actorTurns.isEmpty());
    }

    @Test
    void enteringBurningGrassDealsDamageImmediatelyAndFireExpiresOnLaterTurns() {
        GameSession game = openRoom();
        game.floor().setTerrain(EAST, Terrain.TALL_GRASS);
        assertTrue(Hazards.ignite(game, EAST));
        int hp = game.player().hp();

        assertAction(game, move(game, Direction.EAST), EAST, 100, 1, 100);
        assertEquals(hp - 2, game.player().hp());
        assertTrue(game.player().effects().has(EffectType.BURNING));
        assertEquals(3, game.contents().fireAt(EAST));

        for (int turn = 2; turn <= 4; turn++) {
            assertAction(game, game.submit(new WaitCommand()), EAST, 100, turn, 100L * turn);
            assertEquals(hp - 2 * turn, game.player().hp());
            assertEquals(4 - turn, game.contents().fireAt(EAST));
        }
        assertEquals(Terrain.FLOOR, game.floor().terrainAt(EAST));
    }

    @Test
    void walkingOverGoldTransfersItOnceAndLeavesOtherItemsOnTheFloor() {
        GameSession game = openRoom();
        Item potion = new Potion(Potion.Kind.HASTE, 1);
        game.placeItem(EAST, new Gold(7));
        game.placeItem(EAST, potion);
        int gold = game.player().gold();

        assertAction(game, move(game, Direction.EAST), EAST, 100, 1, 100);
        assertEquals(gold + 7, game.player().gold());
        assertEquals(7, game.stats().goldCollected());
        assertEquals(List.of(potion), game.itemsAt(EAST));

        assertAction(game, move(game, Direction.WEST), START, 100, 2, 200);
        assertAction(game, move(game, Direction.EAST), EAST, 100, 3, 300);
        assertEquals(gold + 7, game.player().gold());
        assertEquals(7, game.stats().goldCollected());
        assertEquals(List.of(potion), game.itemsAt(EAST));
    }

    @Test
    void movementRefreshesVisibilityWhilePreviouslySeenTilesStayExplored() {
        GameSession game = new GameSession(1L, new FixedFloorSource().add("Corridor",
                "#############", "#@..........#", "#############"), "Tester");
        Position farTile = new Position(10, 1);
        assertFalse(game.floor().isVisible(farTile));
        assertFalse(game.floor().isExplored(farTile));

        assertAction(game, move(game, Direction.EAST), EAST, 100, 1, 100);
        assertTrue(game.floor().isVisible(farTile));
        assertTrue(game.floor().isExplored(farTile));

        assertAction(game, move(game, Direction.WEST), START, 100, 2, 200);
        assertFalse(game.floor().isVisible(farTile));
        assertTrue(game.floor().isExplored(farTile));
    }

    private Monster burningDummyAt(Position position) {
        Monster monster = new Monster(MonsterType.TRAINING_DUMMY, position, false);
        monster.applyEffect(EffectType.BURNING, 4, 1);
        return monster;
    }

    private List<GameEvent> watchTalkEvents(GameSession game) {
        List<GameEvent> talkEvents = new ArrayList<>();
        game.events().subscribe(event -> {
            if (event.type() == GameEvent.Type.TALKED) {
                talkEvents.add(event);
            }
        });
        return talkEvents;
    }

    private List<GameEvent> watchDoorChanges(GameSession game) {
        List<GameEvent> doorEvents = new ArrayList<>();
        game.events().subscribe(event -> {
            if (event.type() == GameEvent.Type.DOOR_CHANGED) {
                doorEvents.add(event);
            }
        });
        return doorEvents;
    }

    /**
     * Executes openRoom.
     * @return the result
     */
    private GameSession openRoom() {
        return new GameSession(1L, new FixedFloorSource()
                .add("Room", ".....", ".@...", ".....", "....."), "Tester");
    }

    /**
     * Executes move.
     * @param game the input value
     * @param direction the input value
     * @return the result
     */
    private CommandResult move(GameSession game, Direction direction) {
        return game.submit(new MoveCommand(direction));
    }

    /**
     * Executes assertAction.
     * @param game the input value
     * @param result the input value
     * @param position the input value
     * @param cost the input value
     * @param turn the input value
     * @param tick the input value
     */
    private void assertAction(GameSession game, CommandResult result, Position position,
            int cost, int turn, long tick) {
        assertEquals(cost > 0, result.performed(), result::message);
        assertEquals(cost, result.timeCost());
        assertEquals(position, game.player().position());
        assertEquals(turn, game.turn());
        assertEquals(tick, game.scheduler().now());
        assertEquals(tick, game.player().nextTurn());
        assertSame(game.player(), game.scheduler().peekNext());
    }

    /**
     * Executes watchActor.
     * @param game the input value
     * @param delay the input value
     * @return the result
     */
    private List<Long> watchActor(GameSession game, int delay) {
        List<Long> turns = new ArrayList<>();
        game.scheduler().add(new Actor() {
            @Override
            /**
             * Executes act.
             * @param session the input value
             * @return the result
             */
            protected int act(GameSession session) {
                turns.add(session.scheduler().now());
                return 100;
            }
        }, delay);
        return turns;
    }

    /**
     * Executes assertCompanionOnCurrentFloor.
     * @param game the input value
     * @param companion the input value
     */
    private void assertCompanionOnCurrentFloor(GameSession game, Companion companion) {
        assertSame(companion, game.companion());
        assertTrue(game.scheduler().contains(companion));
        assertTrue(game.floor().isPassable(companion.position()));
        assertTrue(companion.position().isAdjacentTo(game.player().position()));
    }
}
