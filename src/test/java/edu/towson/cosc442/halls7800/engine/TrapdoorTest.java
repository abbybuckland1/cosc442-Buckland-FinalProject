package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import org.junit.jupiter.api.Test;

class TrapdoorTest {
    @Test
    void livingGuardianBlocksTrapdoorDescent() {
        // Arrange
        GameSession game = gameWithTrapdoor();
        Monster guardian = new Monster(MonsterType.SPAGHETTI_HYDRA, new Position(5, 1), false);
        game.addMonster(guardian);
        int startingHp = game.player().hp();

        // Act
        game.submit(new MoveCommand(Direction.EAST));

        // Assert
        assertEquals(0, game.depth());
        assertEquals(startingHp - 3, game.player().hp());
    }

    @Test
    void defeatedGuardianAllowsTrapdoorDescent() {
        // Arrange
        GameSession game = gameWithTrapdoor();
        Monster guardian = new Monster(MonsterType.SPAGHETTI_HYDRA, new Position(5, 1), false);
        guardian.takeDamage(guardian.hp());
        game.contents().addMonster(guardian);
        int startingHp = game.player().hp();

        // Act
        game.submit(new MoveCommand(Direction.EAST));

        // Assert
        assertEquals(1, game.depth());
        assertEquals(startingHp - 3, game.player().hp());
    }

    @Test
    void noGuardianAllowsTrapdoorDescent() {
        // Arrange
        GameSession game = gameWithTrapdoor();
        int startingHp = game.player().hp();

        // Act
        game.submit(new MoveCommand(Direction.EAST));

        // Assert
        assertEquals(1, game.depth());
        assertEquals(startingHp - 3, game.player().hp());
    }

    private GameSession gameWithTrapdoor() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Trapdoor floor", "#######", "#@..#.#", "#######")
                .add("Floor below", "#####", "#<..#", "#####")
                .add("Deepest floor", "#####", "#<..#", "#####");
        GameSession game = new GameSession(1L, source, "Tester");
        game.contents().addTrap(new Position(2, 1), new Trap(Trap.Type.TRAPDOOR, true));
        return game;
    }
}
