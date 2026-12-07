package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.AsciiRenderer;
import edu.towson.cosc442.halls7800.engine.CommandCodec;
import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.Examiner;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.engine.PickUpCommand;
import edu.towson.cosc442.halls7800.engine.SearchCommand;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayRunnerTest {

    @Test
    void savedRecordReplaysToTheSameState() {
        GameSession original = GameFactory.newGame(2024L, "Ada", Difficulty.GRADUATE);
        for (int i = 0; i < 5; i++) {
            original.submit(new MoveCommand(Direction.EAST));
            original.submit(new SearchCommand());
            original.submit(new WaitCommand());
        }

        RunRecord saved = RunRecord.parse(RunRecord.of(original).toText());
        GameSession restored = ReplayRunner.replay(saved);

        assertEquals(original.turn(), restored.turn());
        assertEquals(original.player().position(), restored.player().position());
        assertEquals(original.render(), restored.render());
    }

    @Test
    void continuingAcrossAStunnedTurnPreservesStateAndRecording(@TempDir Path directory) {
        GameSession original = GameFactory.newGame(62L, "Ada", Difficulty.FRESHMAN);
        // These normal commands lead from the Atrium to a generated snare on floor one.
        String approach = """
                M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST M:EAST
                M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST
                M:EAST M:EAST M:EAST M:EAST M:EAST S:D
                M:NORTH M:NORTH M:NORTH M:NORTH M:NORTH M:NORTH
                M:NORTH M:NORTH M:NORTH M:NORTH M:NORTH
                """;
        for (String token : approach.strip().split("\\s+")) {
            CommandCodec.apply(original, token);
        }
        assertEquals(1, original.depth());
        assertEquals(1, original.player().effects().remaining(EffectType.STUNNED));

        SaveStore store = new SaveStore(directory);
        GameSession beforeStunnedTurn = saveAndContinue(store, original);
        assertSameState(original, beforeStunnedTurn);
        assertEquals(RunRecord.of(original), RunRecord.of(beforeStunnedTurn));

        var snarePosition = original.player().position();
        assertTrue(original.submit(new MoveCommand(Direction.SOUTH)).performed());
        assertEquals(snarePosition, original.player().position());
        assertEquals(0, original.player().effects().remaining(EffectType.STUNNED));

        GameSession afterStunnedTurn = saveAndContinue(store, original);
        assertSameState(original, afterStunnedTurn);

        assertTrue(original.submit(new SearchCommand()).performed());
        assertTrue(afterStunnedTurn.submit(new SearchCommand()).performed());
        assertSameState(original, afterStunnedTurn);

        RunRecord expectedRecord = RunRecord.of(original);
        assertEquals("W", expectedRecord.actions().get(expectedRecord.actions().size() - 2));
        for (int i = 0; i < 2; i++) {
            afterStunnedTurn = saveAndContinue(store, afterStunnedTurn);
            assertSameState(original, afterStunnedTurn);
            assertEquals(expectedRecord, RunRecord.of(afterStunnedTurn));
        }
    }


    @Test
    void preShrineRecordingMatchesTheOriginalSeededFloor() {
        // Arrange
        GameSession original = enterFloorOne();
        RunRecord record = RunRecord.parse(RunRecord.of(original).toText());

        // Act
        GameSession replay = ReplayRunner.replay(record);

        // Assert
        assertEquals(new Position(7, 27), replay.player().position());
        assertEquals(14, replay.turn());
        assertEquals(1400, replay.scheduler().now());
        assertEquals(40, replay.player().hp());
        assertEquals(-1785889193, replay.render().hashCode());

        // Captured before shrine implementation. Include terrain, monsters and item piles.
        StringBuilder floor = new StringBuilder(AsciiRenderer.render(replay.floor(), null, false));
        for (var monster : replay.monsters()) {
            floor.append(monster.type()).append(monster.position()).append(monster.hp());
        }
        for (int y = 0; y < replay.floor().height(); y++) {
            for (int x = 0; x < replay.floor().width(); x++) {
                Position position = new Position(x, y);
                for (Item item : replay.itemsAt(position)) {
                    floor.append(position).append(replay.describe(item));
                }
            }
        }
        assertEquals(26204348, floor.toString().hashCode());
    }

    @Test
    void continuingRebuildsTheUsedShrineAndIdentifiedItem(@TempDir Path directory) {
        // Arrange
        GameSession original = enterFloorOne();
        // Reach the dagger, pick it up, then walk back through the door to the shrine.
        String route = "M:NORTH ".repeat(19) + "M:EAST ".repeat(6) + "M:SOUTH ".repeat(3) + "G "
                + "M:NORTH ".repeat(3) + "M:WEST ".repeat(6) + "M:SOUTH ".repeat(16)
                + "M:EAST ".repeat(18) + "M:NORTH M:NORTH M:EAST";
        for (String token : route.strip().split(" ")) {
            CommandCodec.apply(original, token);
        }
        Position altar = new Position(23, 23);
        assertEquals(altar, original.player().position());
        assertEquals(Terrain.ALTAR, original.floor().terrainAt(altar));
        Item dagger = original.player().inventory().get(5);
        assertFalse(original.identification().isIdentified(dagger));

        // Act
        CommandCodec.apply(original, "R:5");
        GameSession restored = saveAndContinue(new SaveStore(directory), original);

        // Assert
        assertSameState(original, restored);
        assertTrue(Examiner.describe(restored, altar).contains("2 charges"));
        assertEquals(Examiner.describe(original, altar), Examiner.describe(restored, altar));
        assertTrue(restored.identification().isIdentified(restored.itemsAt(altar).get(0)));
        assertTrue(original.submit(new PickUpCommand()).performed());
        assertTrue(restored.submit(new PickUpCommand()).performed());
        assertSameState(original, restored);
        assertEquals(RunRecord.of(original), RunRecord.of(restored));
    }

    private static GameSession enterFloorOne() {
        GameSession game = GameFactory.newGame(62L, "Ada", Difficulty.FRESHMAN);
        String approach = """
                M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST M:EAST
                M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST M:NORTH_EAST
                M:EAST M:EAST M:EAST M:EAST M:EAST S:D
                """;
        for (String token : approach.strip().split("\\s+")) {
            CommandCodec.apply(game, token);
        }
        return game;
    }

    private static GameSession saveAndContinue(SaveStore store, GameSession session) {
        RunRecord record = RunRecord.of(session);
        store.saveRun(record);
        RunRecord loaded = store.loadRun().orElseThrow();
        assertEquals(record, loaded);
        return ReplayRunner.replay(loaded);
    }

    private static void assertSameState(GameSession expected, GameSession actual) {
        assertAll(
                () -> assertEquals(expected.turn(), actual.turn(), "player turn"),
                () -> assertEquals(expected.scheduler().now(), actual.scheduler().now(), "scheduler time"),
                () -> assertEquals(expected.depth(), actual.depth(), "floor"),
                () -> assertEquals(expected.player().position(), actual.player().position(), "player position"),
                () -> assertEquals(expected.player().hp(), actual.player().hp(), "player HP"),
                () -> assertEquals(expected.player().effects().remaining(EffectType.STUNNED),
                        actual.player().effects().remaining(EffectType.STUNNED), "stun duration"),
                () -> assertEquals(expected.render(), actual.render(), "rendered floor"));
    }
}
