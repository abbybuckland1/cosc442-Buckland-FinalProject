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
    void speedEffectsScaleWeaponAndMovementCostsIndependently(
            EffectType effect, int attackCost, int movementCost) {
        equipHammer();
        player.effects().apply(effect, 3, 1);

        assertEquals(attackCost, player.attackCost());
        assertEquals(movementCost, player.actionCost());
    }

    @Test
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

    private void equipHammer() {
        Weapon hammer = new Weapon(Weapon.Kind.GREAT_HAMMER, 1, true);
        assertTrue(player.inventory().add(hammer));
        player.setWeapon(hammer);
    }
}
