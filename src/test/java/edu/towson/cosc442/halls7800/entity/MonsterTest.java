package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.combat.DamageType;
import edu.towson.cosc442.halls7800.effect.EffectManager;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MonsterTest {
    @ParameterizedTest
    @CsvSource({"OFF_BY_ONE_GOBLIN,false,WANDERING", "OFF_BY_ONE_GOBLIN,true,SLEEPING",
        "ROOTKIT_LURKER,false,SLEEPING"})
    /**
     * Tests that alerting a sleeping or wandering monster transitions it to the hunting state.
     * @param type the type of the monster being tested
     * @param asleep whether the monster starts asleep
     * @param initial the monster's initial state before alerting
     */
    void alertTransitionsSleepingAndWanderingMonstersToHunting(
            MonsterType type, boolean asleep, Monster.State initial) {
        Monster monster = new Monster(type, new Position(2, 1), asleep);

        assertEquals(initial, monster.state());
        assertEquals(initial == Monster.State.SLEEPING, monster.isHelpless());
        monster.alert();
        assertEquals(Monster.State.HUNTING, monster.state());
    }

    @ParameterizedTest
    @CsvSource({
        "FIREWALL_ELEMENTAL,FIRE,BURNING,true", "FIREWALL_ELEMENTAL,POISON,POISONED,true",
        "OFF_BY_ONE_GOBLIN,FIRE,BURNING,false", "OFF_BY_ONE_GOBLIN,POISON,POISONED,false"
    })
    /**
     * Tests that a monster immune to certain damage types also resists corresponding status effects.
     * @param type the type of the monster being tested
     * @param damage the type of damage applied
     * @param effect the status effect to be applied
     * @param immune expected immunity status to the damage and effect
     */
    void damageImmunityAlsoPreventsMatchingStatus(
            MonsterType type, DamageType damage, EffectType effect, boolean immune) {
        Monster monster = new Monster(type, new Position(2, 1), false);

        assertEquals(immune, monster.isImmuneTo(damage));
        assertEquals(immune ? EffectManager.Outcome.RESISTED : EffectManager.Outcome.APPLIED,
                monster.applyEffect(effect, 3, 2));
        assertEquals(immune ? 0 : 3, monster.effects().remaining(effect));
    }

    @Test
    /**
     * Verifies that repeated fear effects keep the longest duration and that leaving the fleeing state resets its counter.
     */
    void repeatedFearKeepsTheLongerDurationAndLeavingFleeResetsItsCounter() {
        Monster monster = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), false);
        monster.frighten(3);
        monster.countFleeingTurn();
        monster.countDownFear();
        monster.frighten(1);
        monster.alert();

        assertEquals(Monster.State.FLEEING, monster.state());
        assertEquals(2, monster.fearTurns());
        assertEquals(1, monster.turnsFleeing());
        monster.countDownFear();
        monster.countDownFear();
        monster.countDownFear();
        assertEquals(0, monster.fearTurns());

        monster.setState(Monster.State.HUNTING);
        assertEquals(0, monster.turnsFleeing());
    }
}
