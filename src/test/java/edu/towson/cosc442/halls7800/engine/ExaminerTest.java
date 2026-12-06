package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.persist.RunRecord;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExaminerTest {
    private static final Position DEFEAT_TILE = new Position(3, 1);
    private static final Position NEARBY_TILE = new Position(2, 1);
    private static final String REVIEW_TITLE = "Rate My Professors - Anonymous Student Review";

    @Test
    void visibleBossDefeatTileShowsExactReviewWithoutSpendingATurn() {
        // Arrange
        GameSession game = gameWithBurningBoss();
        assertFalse(Examiner.describe(game, DEFEAT_TILE).contains(REVIEW_TITLE));
        game.submit(new WaitCommand());
        int turn = game.turn();
        long tick = game.scheduler().now();
        List<String> recording = List.copyOf(game.recording());

        // Act
        String description = Examiner.describe(game, DEFEAT_TILE);

        // Assert
        assertEquals("Terrain: floor.\n\n" + REVIEW_TITLE
                + "\nQuality: 1.0/5\nDifficulty: 5.0/5\nWould take again: No\n\n"
                + "\"asked if he curves the final and he pulled out a weapon. "
                + "at this point i am paying tuition to be a victim.\"", description);
        assertFalse(Examiner.describe(game, NEARBY_TILE).contains(REVIEW_TITLE));
        assertEquals(turn, game.turn());
        assertEquals(tick, game.scheduler().now());
        assertEquals(recording, game.recording());
    }

    @Test
    void regularMonsterDefeatLeavesOrdinaryDescription() {
        // Arrange
        GameSession game = newGame();
        Monster rat = new Monster(MonsterType.GIANT_RAT, DEFEAT_TILE, false);
        game.addMonster(rat);
        rat.takeDamage(rat.hp());
        game.killMonster(rat, null);

        // Act
        String description = Examiner.describe(game, DEFEAT_TILE);

        // Assert
        assertEquals("Terrain: floor.", description);
    }

    @Test
    void rememberedBossDefeatTileHidesReviewOutsideVisibility() {
        // Arrange
        GameSession game = gameWithBurningBoss();
        game.submit(new WaitCommand());
        assertTrue(Examiner.describe(game, DEFEAT_TILE).contains(REVIEW_TITLE));
        game.floor().setTerrain(NEARBY_TILE, Terrain.WALL);
        game.refreshVisibility();

        // Act
        String description = Examiner.describe(game, DEFEAT_TILE);

        // Assert
        assertTrue(game.floor().isExplored(DEFEAT_TILE));
        assertFalse(game.floor().isVisible(DEFEAT_TILE));
        assertEquals("You remember a floor there.", description);
    }

    @Test
    void bossDefeatReviewStaysOnItsFloor() {
        // Arrange
        GameSession game = gameWithBurningBoss();
        game.submit(new WaitCommand());

        // Act
        game.changeFloor(1);
        String onOtherFloor = Examiner.describe(game, DEFEAT_TILE);
        game.changeFloor(0);
        String afterReturning = Examiner.describe(game, DEFEAT_TILE);

        // Assert
        assertEquals("Terrain: floor.", onOtherFloor);
        assertTrue(afterReturning.contains(REVIEW_TITLE));
    }

    @Test
    void recordedBossDefeatRecreatesTheReviewWhenReplayed() {
        // Arrange
        GameSession original = gameWithBurningBoss();
        original.submit(new WaitCommand());
        RunRecord saved = RunRecord.parse(RunRecord.of(original).toText());
        GameSession replay = gameWithBurningBoss();

        // Act
        for (String action : saved.actions()) {
            CommandCodec.apply(replay, action);
        }

        // Assert
        String description = Examiner.describe(replay, DEFEAT_TILE);
        assertEquals(List.of("W"), saved.actions());
        assertEquals(original.turn(), replay.turn());
        assertTrue(description.contains(REVIEW_TITLE));
        assertEquals(Examiner.describe(original, DEFEAT_TILE), description);
    }

    private GameSession newGame() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Boss floor", "######", "#@...#", "######")
                .add("Other floor", "######", "#@...#", "######");
        return new GameSession(1L, source, "Tester");
    }

    private GameSession gameWithBurningBoss() {
        GameSession game = newGame();
        Monster boss = new Monster(MonsterType.SPAGHETTI_HYDRA, DEFEAT_TILE, false);
        game.addMonster(boss);
        boss.takeDamage(boss.hp() - 1);
        boss.applyEffect(EffectType.BURNING, 1, 2);
        game.scheduler().reschedule(boss, 1);
        return game;
    }
}
