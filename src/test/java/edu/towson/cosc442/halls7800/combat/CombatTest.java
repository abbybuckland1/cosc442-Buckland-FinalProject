package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertAll;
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
import edu.towson.cosc442.halls7800.quest.Quest;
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
    /**
     * Performs an attack and verifies the resulting events, monster survival, and damage reporting.
     * @param hit Indicates whether the attack hits.
     * @param damage The amount of damage dealt by the attack.
     * @param eventType The type of game event to expect for the attack outcome.
     */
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
    /**
     * Executes a lethal attack that removes the monster from the game and appropriately credits the player or companion with kills and experience.
     * @param companionKill Flag indicating if the killing blow is delivered by the companion instead of the player.
     */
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
    /**
     * Processes a lethal hit on the player, reporting actual damage taken and ending the game run.
     */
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
    /**
     * Handles a lethal hit on the companion by removing it from the game schedule while keeping the player alive and the game running.
     */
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
    /**
     * Simulates defeating the registrar boss, which drops a diploma on the altar and records the boss defeat in game stats.
     */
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
    /**
     * Tests whether an ooze monster splits into two based on surviving health, generation limits, and available space.
     * @param survivingHp The HP remaining after damage to determine splitting eligibility.
     * @param generation The current generation count of the ooze monster.
     * @param space Indicates if there is available space adjacent to split into.
     * @param splits Expected outcome indicating if the ooze should split.
     */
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
    /**
     * Validates the behavior of a thief monster stealing gold only after receiving damage and dropping stolen gold upon death.
     * @param startingGold Initial amount of gold the player has before theft.
     * @param damage Damage dealt to trigger theft behavior.
     * @param stolen Expected amount of gold stolen by the thief.
     */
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
    /**
     * Verifies that a successful hit inflicts a poison effect, reports it, and applies poison damage on the victim's subsequent action.
     */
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

    /**
     * Creates and returns a new GameSession with a predefined open room layout for testing purposes.
     * @return A new game session initialized with an open room layout.
     */
    @Test
    void creditedMutantKillAdvancesTheActiveTrialOnTheNextTurn() {
        GameSession game = openRoom();
        Quest trial = game.quests().get(Quest.Id.MUTATION_TRIAL);
        trial.start();
        Monster mutant = addMonster(game, MonsterType.MUTANT);
        mutant.takeDamage(mutant.hp() - 1);
        game.setRng(RandomStream.LOOT, new ScriptedRng(99, 99));
        scriptHit(game);

        assertTrue(Combat.attackWith(game, game.player(), mutant, fixedDamage(1), false).killed());
        assertFalse(game.scheduler().contains(mutant));

        game.submit(new WaitCommand());

        assertEquals(1, trial.progress());
        assertEquals(1, game.player().kills());
    }

    @Test
    void fullyAbsorbedBiteBlocksPoisonAndHurtEvent() {
        // Arrange
        GameSession game = openRoom();
        Monster attacker = addMonster(game, MonsterType.LINKED_LIST_CENTIPEDE);
        game.player().applyEffect(EffectType.SHIELDED, 3, 4);
        AttackProfile bite = new AttackProfile(10, 3, 3, DamageType.ARCANE,
                0, EffectType.POISONED, 100, 2, 2, "bite");
        int hp = game.player().hp();
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0));

        // Act
        AttackResult result = Combat.attackWith(game, attacker, game.player(), bite, false);

        // Assert
        assertTrue(result.hit());
        assertEquals(0, result.damage());
        assertEquals(3, result.absorbed());
        assertEquals(hp, game.player().hp());
        assertEquals(1, game.player().effects().magnitude(EffectType.SHIELDED));
        assertTrue(events.stream().anyMatch(event -> event.type() == GameEvent.Type.MESSAGE
                && event.message().contains("for 0 (3 absorbed)")));
        assertAll(
                () -> assertFalse(game.player().effects().has(EffectType.POISONED), "Poison was applied"),
                () -> assertTrue(gameplayEvents(events).isEmpty(), "A combat event was sent: " + gameplayEvents(events)));
    }

    @Test
    void partiallyAbsorbedBiteStillPoisonsAndSignalsHurt() {
        // Arrange
        GameSession game = openRoom();
        Monster attacker = addMonster(game, MonsterType.LINKED_LIST_CENTIPEDE);
        game.player().applyEffect(EffectType.SHIELDED, 3, 1);
        AttackProfile bite = new AttackProfile(10, 3, 3, DamageType.ARCANE,
                0, EffectType.POISONED, 100, 2, 2, "bite");
        int hp = game.player().hp();
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0));

        // Act
        AttackResult result = Combat.attackWith(game, attacker, game.player(), bite, false);

        // Assert
        assertTrue(result.hit());
        assertEquals(2, result.damage());
        assertEquals(1, result.absorbed());
        assertEquals(hp - 2, game.player().hp());
        assertFalse(game.player().effects().has(EffectType.SHIELDED));
        assertTrue(game.player().effects().has(EffectType.POISONED));
        assertEquals(List.of(new GameEvent(GameEvent.Type.PLAYER_HURT, null, game.player().position(), 0)),
                gameplayEvents(events));
    }

    @Test
    void unshieldedBiteStillPoisonsAndSignalsHurt() {
        // Arrange
        GameSession game = openRoom();
        Monster attacker = addMonster(game, MonsterType.LINKED_LIST_CENTIPEDE);
        AttackProfile bite = new AttackProfile(10, 3, 3, DamageType.ARCANE,
                0, EffectType.POISONED, 100, 2, 2, "bite");
        int hp = game.player().hp();
        List<GameEvent> events = listen(game);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0));

        // Act
        AttackResult result = Combat.attackWith(game, attacker, game.player(), bite, false);

        // Assert
        assertTrue(result.hit());
        assertEquals(3, result.damage());
        assertEquals(0, result.absorbed());
        assertEquals(hp - 3, game.player().hp());
        assertTrue(game.player().effects().has(EffectType.POISONED));
        assertEquals(List.of(new GameEvent(GameEvent.Type.PLAYER_HURT, null, game.player().position(), 0)),
                gameplayEvents(events));
    }

    private GameSession openRoom() {
        return session("#######", "#.....#", "#@....#", "#.....#", "#######");
    }

    /**
     * Initializes a GameSession using a specified floor layout and default tester player.
     * @param layout String array representing the floor plan layout.
     * @return A game session based on the provided layout.
     */
    private GameSession session(String... layout) {
        return new GameSession(1L, new FixedFloorSource().add("Arena", layout), "Tester");
    }

    /**
     * Adds a monster of the specified type at a fixed position to the given game session.
     * @param game The game session to add the monster to.
     * @param type The type of monster to add.
     * @return The monster instance added to the game session.
     */
    private Monster addMonster(GameSession game, MonsterType type) {
        Monster monster = new Monster(type, TARGET, false);
        game.addMonster(monster);
        return monster;
    }

    /**
     * Configures the game's RNG to produce scripted attack hits for predictable combat testing.
     * @param game The game session to configure RNG for.
     */
    private void scriptHit(GameSession game) {
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0));
    }

    /**
     * Creates an attack profile with fixed damage values for controlled combat tests.
     * @param damage The fixed damage value to use for the attack profile.
     * @return An AttackProfile instance with specified fixed damage.
     */
    private AttackProfile fixedDamage(int damage) {
        return new AttackProfile(10, damage, damage, DamageType.ARCANE, 0, null, 0, 0, 0, "strike");
    }

    /**
     * Subscribes and collects game events emitted during the session for observation and assertions.
     * @param game The game session to observe events from.
     * @return A list of game events collected during the session.
     */
    private List<GameEvent> listen(GameSession game) {
        List<GameEvent> events = new ArrayList<>();
        game.events().subscribe(events::add);
        return events;
    }

    /**
     * Filters out message-type events from a list, returning only core gameplay-related game events.
     * @param events The list of game events to filter.
     * @return A list of filtered game events excluding message types.
     */
    private List<GameEvent> gameplayEvents(List<GameEvent> events) {
        return events.stream().filter(event -> event.type() != GameEvent.Type.MESSAGE).toList();
    }

    /**
     * Retrieves all gold quantities present at a specific position in the game session.
     * @param game The game session to query.
     * @param position The position within the game to check for gold.
     * @return A list of gold quantities located at the specified position.
     */
    private List<Integer> goldAt(GameSession game, Position position) {
        return game.contents().itemsAt(position).stream().filter(Gold.class::isInstance)
                .map(Gold.class::cast).map(Gold::quantity).toList();
    }
}
