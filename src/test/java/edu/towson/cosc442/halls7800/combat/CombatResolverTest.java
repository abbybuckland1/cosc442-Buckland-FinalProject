package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class CombatResolverTest {

    private final Player player = new Player("Tester", new Position(1, 1));
    private final Monster goblin = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), false);

    @Test
    /**
     * Verifies that a successful hit deals damage equal to rolled damage minus armor value.
     */
    void hitDealsRolledDamageMinusArmor() {
        // hit roll 10, no crit (50), damage roll index 3 -> 4, armor roll 1
        ScriptedRng rng = new ScriptedRng(10, 50, 3, 1);

        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), rng);

        assertTrue(result.hit());
        assertEquals(3, result.damage());
        assertEquals(MonsterType.OFF_BY_ONE_GOBLIN.maxHp() - 3, goblin.hp());
    }

    @ParameterizedTest
    @CsvSource({"-14,5", "-13,5", "-12,10", "0,70", "4,90", "5,95", "6,95"})
    /**
     * Tests that the hit chance calculation clamps correctly at both low and high ends of difference values.
     * @param difference The difference value affecting hit chance calculation.
     * @param expected The expected clamped hit chance percentage.
     */
    void hitChanceClampsAtBothEnds(int difference, int expected) {
        assertEquals(expected, CombatResolver.hitChance(20 + difference, 20));
    }

    @ParameterizedTest
    @CsvSource({"false,69,true", "false,70,false", "true,49,true", "true,50,false"})
    /**
     * Determines whether a hit roll must be below the calculated hit chance considering blindness effects.
     * @param blinded Indicates if the attacker is blinded.
     * @param roll The hit roll value to test.
     * @param hit Expected outcome indicating if the attack hits.
     */
    void hitRollMustBeBelowChanceIncludingBlindness(boolean blinded, int roll, boolean hit) {
        if (blinded) {
            player.effects().apply(EffectType.BLINDED, 2, 1);
        }
        goblin.effects().apply(EffectType.SHIELDED, 3, 1);
        int hp = goblin.hp();
        AttackProfile attack = AttackProfile.basic(goblin.evasion(), 3, 3, 0, "strike");
        ScriptedRng rng = hit ? new ScriptedRng(roll, 99, 0, 0) : new ScriptedRng(roll);

        AttackResult result = CombatResolver.resolve(player, goblin, attack, rng);

        assertEquals(hit, result.hit());
        assertEquals(hit ? 2 : 0, result.damage());
        assertEquals(hit ? 1 : 0, result.absorbed());
        assertEquals(hp - (hit ? 2 : 0), goblin.hp());
        assertEquals(hit ? 0 : 1, goblin.effects().magnitude(EffectType.SHIELDED));
        assertEquals(0, rng.remaining());
    }

    @ParameterizedTest
    @CsvSource({"4,true,8", "5,false,4"})
    /**
     * Checks that critical hits occur at defined thresholds, round odd damage up, and bypass armor.
     * @param roll The roll value determining critical hit occurrence.
     * @param critical Indicates if the attack is a critical hit.
     * @param damage The expected damage after critical hit calculations.
     */
    void criticalThresholdRoundsOddDamageUpAndBypassesArmor(int roll, boolean critical, int damage) {
        AttackProfile attack = AttackProfile.basic(10, 5, 5, 5, "strike");
        ScriptedRng rng = critical ? new ScriptedRng(0, roll, 0) : new ScriptedRng(0, roll, 0, 1);
        int hp = goblin.hp();

        AttackResult result = CombatResolver.resolve(player, goblin, attack, rng);

        assertTrue(result.hit());
        assertEquals(critical, result.critical());
        assertEquals(damage, result.damage());
        assertEquals(hp - damage, goblin.hp());
        assertEquals(0, rng.remaining());
    }

    @ParameterizedTest
    @CsvSource({"SLEEPING,true,5", "STUNNED,false,2"})
    /**
     * Confirms helpless targets are always hit, but only sleeping targets guarantee a critical hit.
     * @param condition The condition affecting the target (e.g., sleep or stunned).
     * @param critical Indicates if the hit is critical.
     * @param damage The expected damage dealt.
     */
    void helplessTargetsAreHitButOnlySleepGuaranteesACritical(String condition, boolean critical, int damage) {
        if (critical) {
            goblin.setState(Monster.State.SLEEPING);
        } else {
            goblin.effects().apply(EffectType.STUNNED, 2, 1);
        }
        AttackProfile attack = AttackProfile.basic(0, 3, 3, 0, "strike");
        ScriptedRng rng = critical ? new ScriptedRng(0) : new ScriptedRng(99, 0, 1);

        AttackResult result = CombatResolver.resolve(player, goblin, attack, rng);

        assertTrue(result.hit(), condition);
        assertEquals(critical, result.critical());
        assertEquals(damage, result.damage());
        assertEquals(0, rng.remaining());
    }

    @ParameterizedTest
    @CsvSource({"PHYSICAL,1,2", "PHYSICAL,2,1", "PHYSICAL,3,0", "PHYSICAL,4,0", "ARCANE,0,3"})
    /**
     * Validates that armor only reduces physical damage and damage cannot be negative after armor reduction.
     * @param type The damage type of the attack.
     * @param armorRoll The rolled armor mitigation value.
     * @param damage The expected final damage after armor reduction.
     */
    void armorReducesOnlyPhysicalDamageAndCannotMakeDamageNegative(
            DamageType type, int armorRoll, int damage) {
        Armor armor = new Armor(Armor.Kind.CHAIN_MAIL, 0, true);
        assertTrue(player.inventory().add(armor));
        player.setWornArmor(armor);
        AttackProfile attack = new AttackProfile(10, 3, 3, type, 0, null, 0, 0, 0, "strike");
        ScriptedRng rng = type == DamageType.PHYSICAL
                ? new ScriptedRng(0, 99, 0, armorRoll) : new ScriptedRng(0, 99, 0);
        int hp = player.hp();

        AttackResult result = CombatResolver.resolve(goblin, player, attack, rng);

        assertTrue(result.hit());
        assertEquals(damage, result.damage());
        assertEquals(hp - damage, player.hp());
        assertEquals(0, rng.remaining());
    }

    @ParameterizedTest
    @EnumSource(value = DamageType.class, names = {"FIRE", "POISON"})
    /**
     * Ensures that immunity prevents damage and status effects, preserving health and shield.
     * @param type The damage type against which immunity is tested.
     */
    void immunityPreservesHealthAndShield(DamageType type) {
        Monster elemental = new Monster(MonsterType.FIREWALL_ELEMENTAL, new Position(2, 1), false);
        elemental.effects().apply(EffectType.SHIELDED, 3, 5);
        EffectType effect = type == DamageType.FIRE ? EffectType.BURNING : EffectType.POISONED;
        AttackProfile attack = new AttackProfile(10, 6, 6, type, 0, effect, 100, 3, 2, "strike");
        int hp = elemental.hp();

        AttackResult result = CombatResolver.resolve(player, elemental, attack, new ScriptedRng(0, 99, 0));

        assertTrue(result.hit());
        assertTrue(result.immune());
        assertEquals(0, result.damage());
        assertEquals(0, result.absorbed());
        assertEquals(hp, elemental.hp());
        assertEquals(5, elemental.effects().magnitude(EffectType.SHIELDED));
        assertNull(result.inflicted());
        assertFalse(elemental.effects().has(effect));
    }

    @ParameterizedTest
    @CsvSource({"2,0,0,1,4,0", "3,1,1,1,4,0", "3,2,2,0,5,0", "3,3,2,0,5,1"})
    /**
     * Tests that weakness increases damage before shield absorption, affecting damage taken and shields.
     * @param rawDamage The initial raw damage before modifications.
     * @param shieldPoints The amount of shield points available on the target.
     * @param absorbed The amount of damage absorbed by shields.
     * @param dealt The amount of damage dealt to health after absorption.
     * @param remainingHp The target's remaining health after damage.
     * @param remainingShield The target's remaining shield points after absorption.
     */
    void weaknessScalesDamageBeforeShieldAbsorption(int rawDamage, int shieldPoints,
            int absorbed, int dealt, int remainingHp, int remainingShield) {
        player.effects().apply(EffectType.WEAKENED, 3, 1);
        if (shieldPoints > 0) {
            goblin.effects().apply(EffectType.SHIELDED, 3, shieldPoints);
        }
        goblin.takeDamage(goblin.hp() - 5);
        AttackProfile attack = new AttackProfile(10, rawDamage, rawDamage, DamageType.ARCANE,
                0, null, 0, 0, 0, "strike");

        AttackResult result = CombatResolver.resolve(player, goblin, attack, new ScriptedRng(0, 99, 0));

        assertEquals(absorbed, result.absorbed());
        assertEquals(dealt, result.damage());
        assertEquals(remainingHp, goblin.hp());
        assertFalse(result.killed());
        assertEquals(remainingShield, goblin.effects().magnitude(EffectType.SHIELDED));
    }

    @ParameterizedTest
    @CsvSource({"29,6,true,false", "30,6,false,false", "29,5,false,true", "29,4,false,true"})
    /**
     * Determines if a damaging hit applies a status effect only to survivors when effect chance is below threshold.
     * @param effectRoll The roll determining if the status effect is applied.
     * @param hp The target's health prior to the hit.
     * @param poisoned Indicates if the target is expected to be poisoned.
     * @param killed Indicates if the hit kills the target.
     */
    void damagingHitAppliesEffectBelowChanceOnlyToSurvivors(
            int effectRoll, int hp, boolean poisoned, boolean killed) {
        goblin.takeDamage(goblin.hp() - hp);
        AttackProfile attack = new AttackProfile(10, 5, 5, DamageType.ARCANE,
                0, EffectType.POISONED, 30, 3, 2, "strike");
        ScriptedRng rng = killed ? new ScriptedRng(0, 99, 0) : new ScriptedRng(0, 99, 0, effectRoll);

        AttackResult result = CombatResolver.resolve(player, goblin, attack, rng);

        assertEquals(Math.min(5, hp), result.damage());
        assertEquals(Math.max(0, hp - 5), goblin.hp());
        assertEquals(killed, result.killed());
        assertEquals(poisoned ? EffectType.POISONED : null, result.inflicted());
        assertEquals(poisoned ? 3 : 0, goblin.effects().remaining(EffectType.POISONED));
        assertEquals(poisoned ? 2 : 0, goblin.effects().magnitude(EffectType.POISONED));
        assertEquals(0, rng.remaining());
    }
}
