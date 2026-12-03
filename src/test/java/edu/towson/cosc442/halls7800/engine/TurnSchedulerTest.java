package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TurnSchedulerTest {

    /** An actor that counts its actions and always spends the same amount of time. */
    private static final class CountingActor extends Actor {
        private final int cost;
        private int actions;

        CountingActor(int cost) {
            this.cost = cost;
        }

        @Override
        protected int act(GameSession session) {
            actions++;
            return cost;
        }
    }

    @Test
    void fasterActorActsMoreOften() {
        GameSession game = new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
        CountingActor fast = new CountingActor(50);
        CountingActor normal = new CountingActor(100);
        game.scheduler().add(fast, 1);
        game.scheduler().add(normal, 1);

        for (int i = 0; i < 4; i++) {
            game.submit(new WaitCommand());
        }

        assertEquals(8, fast.actions);
        assertEquals(4, normal.actions);
    }

    @Test
    void playerWinsTiesAndEarlierActorsRunInInsertionOrder() {
        GameSession game = emptyRoom();
        TurnScheduler scheduler = game.scheduler();
        List<String> actions = new ArrayList<>();
        scheduler.add(tracingActor("after", actions), 101);
        scheduler.add(tracingActor("first", actions), 99);
        scheduler.add(tracingActor("at", actions), 100);
        scheduler.add(tracingActor("second", actions), 99);

        game.submit(new WaitCommand());

        assertEquals(List.of("first@99", "second@99"), actions);
        assertEquals(100, scheduler.now());
        assertSame(game.player(), scheduler.peekNext());

        game.submit(new WaitCommand());

        assertEquals(List.of("first@99", "second@99", "at@100", "after@101",
                "first@199", "second@199"), actions);
        assertEquals(200, scheduler.now());
    }

    @Test
    void rejectedTimingInputsLeaveTheScheduleUnchanged() {
        TurnScheduler scheduler = new TurnScheduler();
        Actor actor = new CountingActor(100);
        Actor newcomer = new CountingActor(100);
        scheduler.add(actor, 10);

        assertThrows(IllegalArgumentException.class, () -> scheduler.add(newcomer, -1));
        assertThrows(IllegalArgumentException.class, () -> scheduler.delay(actor, -1));
        assertThrows(IllegalArgumentException.class, () -> scheduler.spend(actor, -1));
        assertThrows(IllegalArgumentException.class, () -> scheduler.spend(actor, 0));
        assertEquals(List.of(actor), scheduler.actors());
        assertEquals(10, actor.nextTurn());
    }

    @ParameterizedTest
    @CsvSource({"0", "1"})
    void acceptsZeroAndOneTickForAddAndDelay(int ticks) {
        TurnScheduler scheduler = new TurnScheduler();
        Actor actor = new CountingActor(100);
        scheduler.add(actor, ticks);
        assertEquals(ticks, actor.nextTurn());

        scheduler.delay(actor, ticks);
        assertEquals(2 * ticks, actor.nextTurn());

        scheduler.spend(actor, 1);
        assertEquals(2 * ticks + 1, actor.nextTurn());
    }

    @Test
    void removedActorDoesNotActEvenWhenDueBeforeThePlayer() {
        GameSession game = emptyRoom();
        TurnScheduler scheduler = game.scheduler();
        CountingActor removed = new CountingActor(100);
        CountingActor retained = new CountingActor(100);
        scheduler.add(removed, 0);
        scheduler.add(retained, 1);

        assertTrue(scheduler.remove(removed));
        assertFalse(scheduler.remove(removed));
        game.submit(new WaitCommand());

        assertEquals(0, removed.actions);
        assertEquals(1, retained.actions);
        assertSame(game.player(), scheduler.peekNext());
    }

    @Test
    void clearingOldFloorActorsKeepsThePlayerAndCurrentTime() {
        GameSession game = emptyRoom();
        TurnScheduler scheduler = game.scheduler();
        CountingActor oldFloorActor = new CountingActor(100);
        scheduler.add(oldFloorActor, 1);
        game.submit(new WaitCommand());

        scheduler.clearExcept(game.player());
        assertEquals(List.of(game.player()), scheduler.actors());
        assertEquals(100, game.player().nextTurn());
        List<String> actions = new ArrayList<>();
        scheduler.add(tracingActor("new", actions), 4);

        game.submit(new WaitCommand());

        assertEquals(1, oldFloorActor.actions);
        assertEquals(List.of("new@104"), actions);
        assertEquals(200, scheduler.now());
    }

    private GameSession emptyRoom() {
        return new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
    }

    private Actor tracingActor(String name, List<String> actions) {
        return new Actor() {
            @Override
            protected int act(GameSession session) {
                actions.add(name + "@" + session.scheduler().now());
                return 100;
            }
        };
    }
}
