package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameEvent;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MonsterAiTest {
    @ParameterizedTest
    @CsvSource({"7,false,true", "8,false,true", "9,false,false", "8,true,false"})
    void perceptionRequiresRangeAndClearSight(int distance, boolean wall, boolean visible) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, distance + 1, false);
        if (wall) {
            game.floor().setTerrain(new Position(4, 1), Terrain.WALL);
        }

        assertEquals(visible, MonsterAi.canSee(monster, game.player(), game.floor()));
    }

    @ParameterizedTest
    @CsvSource({"1,59,true", "2,59,true", "2,60,false", "3,24,true", "3,25,false"})
    void sleepersWakeOnlyBelowTheDistanceSpecificThreshold(int distance, int roll, boolean wakes) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, distance + 1, true);
        Position start = monster.position();
        int hp = game.player().hp();
        game.setRng(RandomStream.AI, new ScriptedRng(roll));
        game.setRng(RandomStream.COMBAT, new ScriptedRng());

        assertEquals(100, MonsterAi.takeTurn(monster, game));

        assertEquals(wakes ? Monster.State.HUNTING : Monster.State.SLEEPING, monster.state());
        assertEquals(wakes ? game.player().position() : null, monster.lastKnownPlayerPosition());
        assertEquals(start, monster.position());
        assertEquals(hp, game.player().hp());
    }

    @ParameterizedTest
    @CsvSource({"1,false,true", "2,false,false", "2,true,false"})
    void ambushRequiresAdjacentVisiblePlayer(int distance, boolean wall, boolean wakes) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.ROOTKIT_LURKER, distance + 1, false);
        if (wall) {
            game.floor().setTerrain(new Position(2, 1), Terrain.WALL);
        }
        game.setRng(RandomStream.AI, new ScriptedRng());

        MonsterAi.takeTurn(monster, game);

        assertEquals(wakes ? Monster.State.HUNTING : Monster.State.SLEEPING, monster.state());
    }

    @Test
    void hunterFollowsRememberedPositionThenReturnsToWandering() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, 5, false);
        MonsterAi.takeTurn(monster, game);
        assertEquals(Monster.State.HUNTING, monster.state());
        assertEquals(new Position(4, 1), monster.position());
        assertEquals(new Position(1, 1), monster.lastKnownPlayerPosition());

        game.player().setPosition(new Position(8, 1));
        game.floor().setTerrain(new Position(6, 1), Terrain.WALL);
        for (int x = 3; x >= 1; x--) {
            MonsterAi.takeTurn(monster, game);
            assertEquals(new Position(x, 1), monster.position());
            assertEquals(new Position(1, 1), monster.lastKnownPlayerPosition());
        }

        MonsterAi.takeTurn(monster, game);
        assertEquals(Monster.State.WANDERING, monster.state());
        assertNull(monster.lastKnownPlayerPosition());
    }

    @Test
    void scheduledHunterOpensDoorBeforeEnteringThenAttacksOnALaterTurn() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, 5, false);
        monster.alert();
        monster.setLastKnownPlayerPosition(game.player().position());
        Position doorway = new Position(3, 1);
        game.floor().setTerrain(doorway, Terrain.DOOR_CLOSED);
        game.scheduler().reschedule(monster, 1);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 1, 0));
        int hp = game.player().hp();

        game.submit(new WaitCommand());
        assertEquals(new Position(4, 1), monster.position());
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(doorway));
        game.submit(new WaitCommand());
        assertEquals(new Position(4, 1), monster.position());
        assertEquals(Terrain.DOOR_OPEN, game.floor().terrainAt(doorway));
        game.submit(new WaitCommand());
        assertEquals(doorway, monster.position());
        game.submit(new WaitCommand());
        assertEquals(new Position(2, 1), monster.position());
        assertEquals(0, game.stats().damageTaken());

        game.submit(new WaitCommand());
        assertEquals(new Position(2, 1), monster.position());
        assertEquals(2, game.stats().damageTaken());
        assertEquals(hp - 2, game.player().hp());
        assertEquals(5, game.turn());
        assertEquals(500, game.scheduler().now());
        assertEquals(501, monster.nextTurn());
    }

    @Test
    void monsterThatCannotOpenDoorsStopsAtTheClosedDoor() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.STACK_OVERFLOW_CONSTRUCT, 4, false);
        Position door = new Position(3, 1);
        game.floor().setTerrain(door, Terrain.DOOR_CLOSED);
        monster.alert();
        monster.setLastKnownPlayerPosition(game.player().position());

        assertEquals(150, MonsterAi.takeTurn(monster, game));

        assertEquals(new Position(4, 1), monster.position());
        assertEquals(Terrain.DOOR_CLOSED, game.floor().terrainAt(door));
        assertEquals(0, game.stats().damageTaken());
    }

    @ParameterizedTest
    @CsvSource({"2,true,PLAYER_MELEE", "3,true,COMPANION", "6,false,PLAYER_RANGED",
        "7,false,MOVE"})
    void choosesReachableMeleeBeforeRangedAndMovesOutsideRangedReach(
            int x, boolean companionNearby, String action) {
        GameSession game = session("############", "#@.........#", "#..........#", "############");
        Monster monster = add(game, MonsterType.RECURSIVE_BOLTER, x, false);
        if (companionNearby) {
            assertTrue(game.recruitCompanion());
            game.companion().setPosition(new Position(x, 2));
        }
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);
        int playerHp = game.player().hp();
        int companionHp = companionNearby ? game.companion().hp() : 0;
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0));

        MonsterAi.takeTurn(monster, game);

        boolean hitsPlayer = action.startsWith("PLAYER");
        assertEquals(playerHp - (hitsPlayer ? 2 : 0), game.player().hp());
        if (companionNearby) {
            assertEquals(companionHp - (action.equals("COMPANION") ? 2 : 0), game.companion().hp());
        }
        assertEquals(action.equals("MOVE") ? x - 1 : x, monster.position().x());
        boolean firedBolt = events.stream().anyMatch(event -> event.type() == GameEvent.Type.MESSAGE
                && event.message().contains("a bolt"));
        assertEquals(action.equals("PLAYER_RANGED"), firedBolt);
    }

    @Test
    void blockedDiagonalPreventsMeleeEvenWhenPlayerIsAdjacent() {
        GameSession game = session("#####", "#@#.#", "#...#", "#####");
        Monster monster = new Monster(MonsterType.GIANT_RAT, new Position(2, 2), false);
        game.addMonster(monster);
        monster.alert();
        monster.setLastKnownPlayerPosition(game.player().position());
        game.setRng(RandomStream.COMBAT, new ScriptedRng());

        MonsterAi.takeTurn(monster, game);

        assertEquals(new Position(1, 2), monster.position());
        assertEquals(0, game.stats().damageTaken());
    }

    @ParameterizedTest
    @CsvSource({"5,FLEEING,3", "6,FLEEING,3", "7,HUNTING,5"})
    void hunterFleesAtOrBelowThirtyPercentHp(int hp, Monster.State state, int x) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.SYNTAX_ERROR_SPRITE, 4, false);
        game.player().setPosition(new Position(9, 1));
        monster.setMaxHp(20);
        monster.takeDamage(monster.hp() - hp);
        monster.alert();

        MonsterAi.takeTurn(monster, game);

        assertEquals(state, monster.state());
        assertEquals(new Position(x, 1), monster.position());
    }

    @ParameterizedTest
    @CsvSource({"11,0,0,FLEEING", "12,0,0,HUNTING", "13,0,0,HUNTING",
        "12,0,1,FLEEING", "11,11,0,FLEEING", "11,12,0,HUNTING"})
    void fleeingUsesRecoveryTimeoutAndFearPrecedence(
            int hp, int priorTurns, int fear, Monster.State expected) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.SYNTAX_ERROR_SPRITE, 4, false);
        monster.setMaxHp(20);
        monster.heal(20);
        monster.takeDamage(monster.hp() - hp);
        monster.setState(Monster.State.FLEEING);
        monster.setLastKnownPlayerPosition(game.player().position());
        if (fear > 0) {
            monster.frighten(fear);
        }
        for (int i = 0; i < priorTurns; i++) {
            monster.countFleeingTurn();
        }

        MonsterAi.takeTurn(monster, game);

        assertEquals(expected, monster.state());
        assertEquals(new Position(expected == Monster.State.FLEEING ? 5 : 3, 1), monster.position());
        assertEquals(0, monster.fearTurns());
        assertEquals(expected == Monster.State.FLEEING ? priorTurns + 1 : 0, monster.turnsFleeing());
    }

    @Test
    void lethalPoisonRemovesScheduledMonsterBeforeItCanAttackWithoutAwardingXp() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, 2, false);
        monster.alert();
        monster.takeDamage(5);
        monster.applyEffect(EffectType.POISONED, 2, 1);
        game.scheduler().reschedule(monster, 1);
        game.setRng(RandomStream.COMBAT, new ScriptedRng());
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);

        game.submit(new WaitCommand());

        assertFalse(monster.isAlive());
        assertNull(game.monsterAt(new Position(2, 1)));
        assertFalse(game.scheduler().contains(monster));
        assertEquals(0, game.stats().damageTaken());
        assertEquals(0, game.player().experience());
        assertEquals(0, game.player().kills());
        assertTrue(events.contains(new GameEvent(GameEvent.Type.CREATURE_DIED, null, new Position(2, 1), 0)));
        assertEquals(100, game.scheduler().now());
    }

    @Test
    void stunnedMonsterTicksEffectsAndSpendsHastedCostWithoutAttacking() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, 2, false);
        monster.alert();
        monster.applyEffect(EffectType.STUNNED, 2, 1);
        monster.applyEffect(EffectType.HASTED, 2, 1);
        game.setRng(RandomStream.COMBAT, new ScriptedRng());

        assertEquals(50, MonsterAi.takeTurn(monster, game));

        assertEquals(1, monster.effects().remaining(EffectType.STUNNED));
        assertEquals(1, monster.effects().remaining(EffectType.HASTED));
        assertEquals(new Position(2, 1), monster.position());
        assertEquals(0, game.stats().damageTaken());
    }

    @Test
    void stationaryMonsterTicksBurningWithoutMovingOrAttacking() {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.TRAINING_DUMMY, 2, false);
        monster.alert();
        monster.applyEffect(EffectType.BURNING, 2, 1);
        game.setRng(RandomStream.COMBAT, new ScriptedRng());

        assertEquals(100, MonsterAi.takeTurn(monster, game));

        assertEquals(9, monster.hp());
        assertEquals(1, monster.effects().remaining(EffectType.BURNING));
        assertEquals(new Position(2, 1), monster.position());
        assertEquals(0, game.stats().damageTaken());
    }

    @ParameterizedTest
    @CsvSource({"34,1", "35,0"})
    void regenerationRollMustBeBelowChance(int roll, int healed) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.MEMORY_LEAK_OOZE, 10, true);
        monster.takeDamage(2);
        game.setRng(RandomStream.AI, new ScriptedRng(roll));

        assertEquals(150, MonsterAi.takeTurn(monster, game));

        assertEquals(16 + healed, monster.hp());
        assertEquals(Monster.State.SLEEPING, monster.state());
        assertEquals(new Position(10, 1), monster.position());
    }

    @ParameterizedTest
    @CsvSource({"49,5", "50,3"})
    void confusedHunterChoosesOnlyLegalRandomStepsBelowThreshold(int roll, int x) {
        GameSession game = corridor();
        Monster monster = add(game, MonsterType.GIANT_RAT, 4, false);
        monster.alert();
        monster.applyEffect(EffectType.CONFUSED, 2, 1);
        game.setRng(RandomStream.AI, roll == 49 ? new ScriptedRng(roll, 0) : new ScriptedRng(roll));

        MonsterAi.takeTurn(monster, game);

        assertEquals(new Position(x, 1), monster.position());
        assertEquals(1, monster.effects().remaining(EffectType.CONFUSED));
        assertEquals(0, game.stats().damageTaken());
    }

    private GameSession corridor() {
        return session("############", "#@.........#", "############");
    }

    private GameSession session(String... layout) {
        return new GameSession(1L, new FixedFloorSource().add("Arena", layout), "Tester");
    }

    private Monster add(GameSession game, MonsterType type, int x, boolean asleep) {
        Monster monster = new Monster(type, new Position(x, 1), asleep);
        game.addMonster(monster);
        return monster;
    }
}
