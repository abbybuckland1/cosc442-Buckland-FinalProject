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

        /**
         * Creates a CountingActor that counts its actions and acts with a fixed cost.
         * @param cost the fixed amount of time this actor spends acting
         */
        CountingActor(int cost) {
            this.cost = cost;
        }

        @Override
        /**
         * Records the action with the actor's name and current scheduler time, then spends fixed time acting.
         * @param session the current game session in which the actor acts
         * @return the fixed amount of time spent by this traced action
         */
        protected int act(GameSession session) {
            actions++;
            return cost;
        }
    }

    @Test
    /**
     * Verifies that actors with lower action cost get to act more frequently in the scheduler.
     */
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
    /**
     * Tests that the player wins action time ties and that earlier added actors run in insertion order.
     */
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
    /**
     * Ensures that invalid timing inputs cause exceptions and do not alter the schedule.
     */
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
    /**
     * Validates that zero and one tick are accepted as valid input for add and delay methods in the scheduler.
     * @param ticks the number of ticks to add or delay the actor
     */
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
    /**
     * Checks that an actor removed from the scheduler does not act even if it is scheduled before the player.
     */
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
    /**
     * Verifies clearing old floor actors preserves the player actor and maintains current scheduler time.
     */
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

    /**
     * Creates a new game session with a simple empty room setup for testing.
     * @return a new GameSession initialized with a fixed empty room and a test player
     */
    private GameSession emptyRoom() {
        return new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
    }

    /**
     * Creates an actor that records its actions with timestamps to a list for testing purposes.
     * @param name the identifier string for this actor's actions
     * @param actions the list to record action descriptions and timestamps
     * @return TODO
     */
    private Actor tracingActor(String name, List<String> actions) {
        return new Actor() {
            @Override
            /**
             * Records the action with the actor's name and current scheduler time, then spends fixed time acting.
             * @param session the current game session in which the actor acts
             * @return the fixed amount of time spent by this traced action
             */
            protected int act(GameSession session) {
                actions.add(name + "@" + session.scheduler().now());
                return 100;
            }
        };
    }
}
