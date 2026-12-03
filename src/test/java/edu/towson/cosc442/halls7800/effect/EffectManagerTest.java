package edu.towson.cosc442.halls7800.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EffectManagerTest {

    @Test
    /**
     * Verifies that applying poison repeatedly intensifies its magnitude while preserving the initial duration.
     */
    void repeatedPoisonIntensifies() {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.POISONED, 4, 1);
        effects.apply(EffectType.POISONED, 2, 1);

        assertEquals(2, effects.magnitude(EffectType.POISONED));
        assertEquals(4, effects.remaining(EffectType.POISONED));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    /**
     * Checks that applying an effect with an invalid duration throws an exception and does not modify the existing effect.
     * @param duration The invalid duration value to apply, which should be non-positive.
     */
    void invalidDurationLeavesExistingEffectIntact(int duration) {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.POISONED, 2, 3);

        assertThrows(IllegalArgumentException.class,
                () -> effects.apply(EffectType.POISONED, duration, 5));
        assertEquals(2, effects.remaining(EffectType.POISONED));
        assertEquals(3, effects.magnitude(EffectType.POISONED));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    /**
     * Tests that poison deals damage at each tick including the final one, then expires afterward.
     * @param duration The duration of the poison effect in ticks.
     */
    void poisonDealsDamageOnItsFinalTickThenExpires(int duration) {
        Player player = new Player("Tester", new Position(1, 1));
        EffectManager effects = player.effects();
        effects.apply(EffectType.POISONED, duration, 3);
        int startingHp = player.hp();

        for (int turn = 1; turn <= duration; turn++) {
            effects.tick(player, Terrain.FLOOR);
            assertEquals(startingHp - 3 * turn, player.hp());
            assertEquals(duration - turn, effects.remaining(EffectType.POISONED));
        }
        assertFalse(effects.has(EffectType.POISONED));
        effects.tick(player, Terrain.FLOOR);
        assertEquals(startingHp - 3 * duration, player.hp());
    }

    @ParameterizedTest
    @CsvSource({"1,49", "2,50", "3,50"})
    /**
     * Ensures that extending the haste effect caps its duration correctly and maintains a positive cost reduction.
     * @param extension The number of additional ticks to extend the haste effect.
     * @param expectedDuration The expected capped duration after extension.
     */
    void extendingHasteCapsDurationAndKeepsTheCostPositive(int extension, int expectedDuration) {
        EffectManager effects = new EffectManager();
        assertEquals(EffectManager.Outcome.APPLIED, effects.apply(EffectType.HASTED, 48, 1));
        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.HASTED, extension, 1));

        assertEquals(expectedDuration, effects.remaining(EffectType.HASTED));
        assertEquals(1, effects.modifyActionCost(1));
        assertEquals(37, effects.modifyActionCost(75));
    }

    @ParameterizedTest
    @CsvSource({"1,5,3,5", "5,1,5,3"})
    /**
     * Verifies that refreshing an effect keeps the greater duration and magnitude independently when reapplying.
     * @param duration The duration of the effect being reapplied.
     * @param magnitude The magnitude of the effect being reapplied.
     * @param expectedDuration The expected resulting duration after refresh.
     * @param expectedMagnitude The expected resulting magnitude after refresh.
     */
    void refreshKeepsTheGreaterDurationAndMagnitudeIndependently(
            int duration, int magnitude, int expectedDuration, int expectedMagnitude) {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.BURNING, 3, 3);

        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.BURNING, duration, magnitude));
        assertEquals(expectedDuration, effects.remaining(EffectType.BURNING));
        assertEquals(expectedMagnitude, effects.magnitude(EffectType.BURNING));
    }

    @Test
    /**
     * Confirms that reapplying a stun effect does not extend its duration or increase its magnitude.
     */
    void stunReapplicationDoesNotProlongIt() {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.STUNNED, 1, 1);

        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.STUNNED, 3, 4));
        assertEquals(1, effects.remaining(EffectType.STUNNED));
        assertEquals(1, effects.magnitude(EffectType.STUNNED));
    }

    @Test
    /**
     * Tests that wetness removes burning and prevents it from being reapplied while wet.
     */
    void wetnessExtinguishesFireAndBlocksReapplication() {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.BURNING, 3, 2);
        effects.apply(EffectType.WET, 2, 1);

        assertFalse(effects.has(EffectType.BURNING));
        assertTrue(effects.has(EffectType.WET));
        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.BURNING, 3, 2));
        assertFalse(effects.has(EffectType.BURNING));
    }

    @ParameterizedTest
    @CsvSource({"0,0,5", "4,0,1", "5,0,0", "6,1,0"})
    /**
     * Validates that shield effect correctly absorbs incoming damage, tracks remaining points, and breaks when depleted.
     * @param incoming The incoming damage points to absorb.
     * @param remainder The expected damage points remaining after absorption.
     * @param shieldPoints The expected remaining shield points after absorption.
     */
    void shieldAbsorptionTracksRemainingPointsAndBreaksAtZero(
            int incoming, int remainder, int shieldPoints) {
        EffectManager effects = new EffectManager();
        effects.apply(EffectType.SHIELDED, 3, 5);

        assertEquals(remainder, effects.absorb(incoming));
        assertEquals(shieldPoints, effects.magnitude(EffectType.SHIELDED));
        assertEquals(shieldPoints > 0, effects.has(EffectType.SHIELDED));
        assertEquals(shieldPoints > 0 ? 3 : 0, effects.remaining(EffectType.SHIELDED));
    }
}
