package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameEvent;
import edu.towson.cosc442.halls7800.engine.GamePhase;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Gold;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CombatTest {
    private static final Position TARGET = new Position(3, 2);

    @ParameterizedTest
    @CsvSource({"false,0,ATTACK_MISSED", "true,2,ATTACK_HIT"})
    void attackAlertsSurvivingMonsterAndReportsOutcome(
            boolean hit, int damage, GameEvent.Type eventType) {
        GameSession game = openRoom();
        Monster monster = addMonster(game, MonsterType.GIANT_RAT);
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.COMBAT, hit ? new ScriptedRng(0, 99, 0, 0) : new ScriptedRng(99));

        AttackResult result = Combat.attack(game, game.player(), monster, false);

        assertEquals(hit, result.hit());
        assertEquals(damage, result.damage());
        assertEquals(6 - damage, monster.hp());
        assertEquals(damage, game.stats().damageDealt());
        assertEquals(Monster.State.HUNTING, monster.state());
        assertEquals(game.player().position(), monster.lastKnownPlayerPosition());
        assertTrue(game.scheduler().contains(monster));
        assertEquals(List.of(new GameEvent(eventType, null, TARGET, 0)), gameplayEvents(events));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void lethalAttackRemovesMonsterAndCreditsPlayerOrCompanion(boolean companionKill) {
        GameSession game = openRoom();
        Monster monster = addMonster(game, MonsterType.OFF_BY_ONE_GOBLIN);
        monster.takeDamage(6);
        if (companionKill) {
            assertTrue(game.recruitCompanion());
        }
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 0, 0));
        scriptHit(game);

        AttackResult result = Combat.attackWith(game, companionKill ? game.companion() : game.player(),
                monster, fixedDamage(4), false);

        assertTrue(result.killed());
        assertEquals(3, result.damage());
        assertNull(game.monsterAt(TARGET));
        assertFalse(game.scheduler().contains(monster));
        assertEquals(4, game.player().experience());
        assertEquals(1, game.player().kills());
        assertEquals(1, game.stats().killsByType().get(MonsterType.OFF_BY_ONE_GOBLIN));
        assertEquals(companionKill ? 0 : 3, game.stats().damageDealt());
        if (companionKill) {
            assertEquals(1, game.companion().kills());
        }
        assertEquals(List.of(3), goldAt(game, TARGET));
        assertEquals(List.of(new GameEvent(GameEvent.Type.ATTACK_HIT, null, TARGET, 0),
                new GameEvent(GameEvent.Type.CREATURE_DIED, null, TARGET, 0)), gameplayEvents(events));

        game.submit(new WaitCommand());

        assertEquals(4, game.player().experience());
        assertEquals(1, game.player().kills());
        assertEquals(List.of(3), goldAt(game, TARGET));
    }

    @Test
    void lethalHitOnPlayerReportsActualDamageAndEndsTheRun() {
        GameSession game = openRoom();
        Monster monster = addMonster(game, MonsterType.GIANT_RAT);
        game.player().takeDamage(game.player().hp() - 2);
        List<GameEvent> events = listen(game);
        scriptHit(game);

        AttackResult result = Combat.attackWith(game, monster, game.player(), fixedDamage(5), false);

        assertTrue(result.killed());
        assertEquals(2, result.damage());
        assertEquals(2, game.stats().damageTaken());
        assertEquals(0, game.player().hp());
        assertEquals(GamePhase.DEAD, game.phase());
        assertEquals("slain by " + monster.object(), game.stats().causeOfDeath());
        assertTrue(events.contains(new GameEvent(GameEvent.Type.PLAYER_HURT, null, game.player().position(), 0)));
        assertFalse(game.submit(new WaitCommand()).performed());
        assertEquals(0, game.scheduler().now());
    }

    @Test
    void lethalHitOnCompanionRemovesItsTurnAndLeavesPlayerInGame() {
        GameSession game = openRoom();
        Monster monster = addMonster(game, MonsterType.GIANT_RAT);
        assertTrue(game.recruitCompanion());
        Companion companion = game.companion();
        companion.takeDamage(companion.hp() - 1);
        int playerHp = game.player().hp();
        scriptHit(game);

        AttackResult result = Combat.attackWith(game, monster, companion, fixedDamage(3), false);

        assertTrue(result.killed());
        assertEquals(1, result.damage());
        assertFalse(game.scheduler().contains(companion));
        assertNull(game.companion());
        assertTrue(game.isCompanionResting());
        assertEquals(playerHp, game.player().hp());
        assertEquals(GamePhase.PLAYING, game.phase());
    }

    @Test
    void defeatingRegistrarDropsDiplomaOnAltarAndRecordsBossDefeat() {
        GameSession game = session("#######", "#.....#", "#@..._#", "#.....#", "#######");
        Monster registrar = addMonster(game, MonsterType.HOLLOW_REGISTRAR);
        registrar.takeDamage(registrar.hp() - 1);
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 99));
        scriptHit(game);

        assertTrue(Combat.attackWith(game, game.player(), registrar, fixedDamage(2), false).killed());

        assertEquals(1, game.stats().bossesDefeated());
        assertFalse(game.scheduler().contains(registrar));
        assertNull(game.monsterAt(TARGET));
        assertTrue(events.contains(new GameEvent(GameEvent.Type.BOSS_DEFEATED, null, TARGET, 0)));
        assertEquals(List.of(QuestItem.Kind.DIPLOMA), game.contents().itemsAt(new Position(5, 2)).stream()
                .filter(QuestItem.class::isInstance).map(QuestItem.class::cast).map(QuestItem::kind).toList());
    }

    @ParameterizedTest
    @CsvSource({"3,0,true,false", "4,0,true,true", "4,1,true,true", "4,2,true,false", "4,0,false,false"})
    void oozeSplitsOnlyWithEnoughHealthBelowGenerationLimitAndWithSpace(
            int survivingHp, int generation, boolean space, boolean splits) {
        GameSession game = space ? openRoom() : session("#######", "#######", "##@.###", "#######", "#######");
        Monster parent = addMonster(game, MonsterType.MEMORY_LEAK_OOZE);
        parent.takeDamage(parent.hp() - survivingHp - 2);
        parent.setGeneration(generation);
        scriptHit(game);

        AttackResult result = Combat.attackWith(game, game.player(), parent, fixedDamage(2), false);

        assertEquals(2, result.damage());
        assertEquals(splits ? 2 : 1, game.monsters().size());
        assertEquals(survivingHp, game.monsters().stream().mapToInt(Monster::hp).sum());
        assertEquals(splits ? generation + 1 : generation, parent.generation());
        if (splits) {
            Monster child = game.monsters().stream().filter(monster -> monster != parent).findFirst().orElseThrow();
            assertEquals(2, child.hp());
            assertEquals(2, parent.hp());
            assertEquals(generation + 1, child.generation());
            assertEquals(Monster.State.HUNTING, child.state());
            assertEquals(game.player().position(), child.lastKnownPlayerPosition());
            assertTrue(child.position().isAdjacentTo(parent.position()));
            assertTrue(game.scheduler().contains(child));
        }
    }

    @ParameterizedTest
    @CsvSource({"0,1,0", "10,1,10", "20,1,15", "20,0,0"})
    void thiefRequiresDamageStealsOnceAndDropsStolenGold(int startingGold, int damage, int stolen) {
        GameSession game = openRoom();
        Monster thief = addMonster(game, MonsterType.SESSION_HIJACKER);
        game.player().addGold(startingGold - game.player().gold());
        scriptHit(game);

        Combat.attackWith(game, thief, game.player(), fixedDamage(damage), false);

        assertEquals(startingGold - stolen, game.player().gold());
        assertEquals(stolen, thief.stolenGold());
        assertEquals(stolen > 0 ? Monster.State.FLEEING : Monster.State.WANDERING, thief.state());
        if (stolen > 0) {
            assertTrue(thief.fearTurns() > 0);
            scriptHit(game);
            Combat.attackWith(game, thief, game.player(), fixedDamage(1), false);
            assertEquals(startingGold - stolen, game.player().gold());
        }
        scriptHit(game);
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 99));
        assertTrue(Combat.attackWith(game, game.player(), thief, fixedDamage(20), false).killed());
        assertEquals(stolen > 0 ? List.of(stolen) : List.of(), goldAt(game, TARGET));
    }

    @Test
    void successfulOnHitEffectReportsPoisonAndTicksOnTheVictimsNextAction() {
        GameSession game = openRoom();
        Monster attacker = addMonster(game, MonsterType.LINKED_LIST_CENTIPEDE);
        game.scheduler().remove(attacker);
        AttackProfile poison = new AttackProfile(10, 1, 1, DamageType.ARCANE,
                0, EffectType.POISONED, 100, 2, 2, "bite");
        int hp = game.player().hp();
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0));

        AttackResult result = Combat.attackWith(game, attacker, game.player(), poison, false);

        assertEquals(EffectType.POISONED, result.inflicted());
        assertEquals(hp - 1, game.player().hp());
        assertTrue(events.stream().anyMatch(event -> event.type() == GameEvent.Type.MESSAGE
                && event.message().contains("poisoned")));
        game.submit(new WaitCommand());
        assertEquals(hp - 3, game.player().hp());
        assertEquals(1, game.player().effects().remaining(EffectType.POISONED));
    }

    private GameSession openRoom() {
        return session("#######", "#.....#", "#@....#", "#.....#", "#######");
    }

    private GameSession session(String... layout) {
        return new GameSession(1L, new FixedFloorSource().add("Arena", layout), "Tester");
    }

    private Monster addMonster(GameSession game, MonsterType type) {
        Monster monster = new Monster(type, TARGET, false);
        game.addMonster(monster);
        return monster;
    }

    private void scriptHit(GameSession game) {
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0));
    }

    private AttackProfile fixedDamage(int damage) {
        return new AttackProfile(10, damage, damage, DamageType.ARCANE, 0, null, 0, 0, 0, "strike");
    }

    private List<GameEvent> listen(GameSession game) {
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);
        return events;
    }

    private List<GameEvent> gameplayEvents(List<GameEvent> events) {
        return events.stream().filter(event -> event.type() != GameEvent.Type.MESSAGE).toList();
    }

    private List<Integer> goldAt(GameSession game, Position position) {
        return game.contents().itemsAt(position).stream().filter(Gold.class::isInstance)
                .map(Gold.class::cast).map(Gold::quantity).toList();
    }
}
