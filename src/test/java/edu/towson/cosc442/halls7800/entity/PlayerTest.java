package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.combat.AttackProfile;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.progression.Perk;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlayerTest {
    private final Player player = new Player("Tester", new Position(1, 1));

    @ParameterizedTest
    @CsvSource({"false,6,1,4,100", "true,5,9,17,150"})
    /**
     * Tests that unarmed and upgraded heavy weapon attacks produce distinct attack profiles with specified attributes.
     * @param armed Indicates if the player is armed with the heavy weapon.
     * @param accuracy Expected attack accuracy value.
     * @param minDamage Expected minimum damage value.
     * @param maxDamage Expected maximum damage value.
     * @param cost Expected action cost of the attack.
     */
    void unarmedAndUpgradedHeavyWeaponProduceDifferentProfiles(
            boolean armed, int accuracy, int minDamage, int maxDamage, int cost) {
        if (armed) {
            equipHammer();
        }

        AttackProfile profile = player.meleeAttack();

        assertEquals(accuracy, profile.accuracy());
        assertEquals(minDamage, profile.minDamage());
        assertEquals(maxDamage, profile.maxDamage());
        assertEquals(cost, player.attackCost());
    }

    @ParameterizedTest
    @CsvSource({"HASTED,75,50", "SLOWED,300,200"})
    /**
     * Verifies that speed-related effects independently scale weapon attack costs and movement costs.
     * @param effect The speed-related effect applied to the player.
     * @param attackCost Expected cost of performing an attack under the effect.
     * @param movementCost Expected movement cost under the effect.
     */
    void speedEffectsScaleWeaponAndMovementCostsIndependently(
            EffectType effect, int attackCost, int movementCost) {
        equipHammer();
        player.effects().apply(effect, 3, 1);

        assertEquals(attackCost, player.attackCost());
        assertEquals(movementCost, player.actionCost());
    }

    @Test
    /**
     * Checks that wearing armor reduces evasion and that a stun effect overrides evasion bonuses from level.
     */
    void armorReducesEvasionAndStunOverridesTheLevelBonus() {
        player.gainExperience(8, new ScriptedRng());
        assertEquals(4, player.evasion());
        Armor armor = new Armor(Armor.Kind.PLATE_ARMOR, 1, true);
        assertTrue(player.inventory().add(armor));
        player.setWornArmor(armor);

        assertEquals(8, player.armor());
        assertEquals(1, player.evasion());
        player.effects().apply(EffectType.STUNNED, 1, 1);
        assertEquals(0, player.evasion());
        assertEquals(8, player.armor());
    }

    @ParameterizedTest
    @CsvSource({"101,HUNGRY,5", "100,WEAK,3", "99,WEAK,3", "1,WEAK,3", "0,STARVING,3"})
    /**
     * Tests how weak hunger penalties combine with weapon accuracy based on player's satiety level.
     * @param satiety The player's current satiety value.
     * @param hunger Expected hunger state corresponding to the satiety.
     * @param accuracy Expected melee attack accuracy value under the hunger condition.
     */
    void weakHungerPenaltyCombinesWithWeaponAccuracy(int satiety, Player.Hunger hunger, int accuracy) {
        equipHammer();
        for (int i = Player.STARTING_SATIETY; i > satiety; i--) {
            player.tickHunger();
        }

        assertEquals(hunger, player.hunger());
        assertEquals(accuracy, player.meleeAttack().accuracy());
    }

    @ParameterizedTest
    @CsvSource({"15,13,25", "16,9,17", "17,9,17"})
    /**
     * Verifies that the berserker boost to damage activates only when player HP is strictly below 40% of maximum.
     * @param hp Current hit points of the player.
     * @param minDamage Expected minimum damage with berserker boost.
     * @param maxDamage Expected maximum damage with berserker boost.
     */
    void berserkerBoostStartsStrictlyBelowFortyPercentHp(int hp, int minDamage, int maxDamage) {
        equipHammer();
        ScriptedRng perkRolls = new ScriptedRng(0, 1, 4, 3, 2, 1, 0);
        player.gainExperience(20, perkRolls);
        assertTrue(player.choosePerk(Perk.BERSERKER, perkRolls));
        assertEquals(40, player.maxHp());
        player.takeDamage(player.hp() - hp);

        assertEquals(hp, player.hp());
        assertEquals(minDamage, player.meleeAttack().minDamage());
        assertEquals(maxDamage, player.meleeAttack().maxDamage());
    }

    @ParameterizedTest
    @CsvSource({"7,1,30,20,6,3", "8,2,35,25,7,4", "9,2,35,25,7,4"})
    /**
     * Tests that the first level up preserves any missing HP and increases combat stats appropriately.
     * @param xp Experience points gained.
     * @param level Expected player level after gaining experience.
     * @param maxHp Expected maximum HP after level up.
     * @param hp Expected current HP after preserving missing HP.
     * @param accuracy Expected accuracy stat after level up.
     * @param evasion Expected evasion stat after level up.
     */
    void firstLevelUpPreservesMissingHpAndRaisesCombatStats(
            int xp, int level, int maxHp, int hp, int accuracy, int evasion) {
        player.takeDamage(10);

        player.gainExperience(xp, new ScriptedRng());

        assertEquals(xp, player.experience());
        assertEquals(level, player.level());
        assertEquals(maxHp, player.maxHp());
        assertEquals(hp, player.hp());
        assertEquals(accuracy, player.accuracy());
        assertEquals(evasion, player.evasion());
    }

    /**
     * Equips the player with a great hammer weapon during testing.
     */
    private void equipHammer() {
        Weapon hammer = new Weapon(Weapon.Kind.GREAT_HAMMER, 1, true);
        assertTrue(player.inventory().add(hammer));
        player.setWeapon(hammer);
    }
}
