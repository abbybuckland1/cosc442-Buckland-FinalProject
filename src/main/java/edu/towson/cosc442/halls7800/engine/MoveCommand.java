package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.combat.Combat;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Companion;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterAi;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.quest.Conversations;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.Objects;

/**
 * Moves the player one tile. Walking into a monster attacks it, walking into a friendly character
 * talks to it, walking into a closed door opens it, and walking into a locked vault door with the
 * floor's key unlocks it. A confused player sometimes stumbles in a random direction instead.
 *
 * @param direction the direction the player intends to step
 */
public record MoveCommand(Direction direction) implements Command {

    /**
     * @param direction the direction to step; must not be {@code null}
     */
    public MoveCommand {
        Objects.requireNonNull(direction, "direction");
    }

    @Override
    /**
     * Encodes the move command into a string representation.
     * @return A string representing the encoded move command.
     */
    public String encode() {
        return "M:" + direction.name();
    }

    @Override
    /**
     * Executes the move command in the given game session, handling movement and interactions.
     * @param session the current game session
     * @return The result of executing the move command, indicating success or failure and any messages.
     */
    public CommandResult execute(GameSession session) {
        Player player = session.player();
        Floor floor = session.floor();
        int cost = player.actionCost();
        Direction actual = chooseDirection(session, player);
        boolean stumbled = actual != direction;

        Position from = player.position();
        Position target = from.step(actual);
        Companion doc = session.companion();
        if (doc != null && doc.position().equals(target) && floor.canStep(from, actual, false)) {
            doc.setPosition(from);
            session.moveCreature(player, target);
            return CommandResult.acted(cost, "You swap places with " + Companion.NAME + ".");
        }
        Npc npc = session.npcAt(target);
        if (npc != null) {
            if (stumbled) {
                return CommandResult.acted(cost, "You stumble about in confusion.");
            }
            if (!floor.canStep(from, actual, false)) {
                return CommandResult.rejected("You can't reach " + npc.name() + " from here.");
            }
            session.publish(new GameEvent(GameEvent.Type.TALKED, npc.name(), target, floor.depth()));
            return CommandResult.acted(cost, Conversations.talk(session, npc));
        }
        Monster monster = session.monsterAt(target);
        if (monster != null) {
            return bumpAttack(session, player, monster, floor.canStep(from, actual, false), stumbled, cost);
        }
        return moveOnTerrain(session, player, floor, from, target, actual, stumbled, cost);
    }

    /**
     * Determines the actual direction of movement, possibly altered by player confusion effects.
     * @param session the current game session
     * @param player the player executing the move
     * @return The chosen direction for the player's movement, which may differ from the intended direction if confused.
     */
    private Direction chooseDirection(GameSession session, Player player) {
        if (player.effects().has(EffectType.CONFUSED)
                && session.rng(RandomStream.EFFECTS).percent(MonsterAi.CONFUSED_PERCENT)) {
            return Direction.values()[session.rng(RandomStream.EFFECTS).nextInt(Direction.values().length)];
        }
        return direction;
    }

    /**
     * Performs an attack on a monster when the player moves into its tile, handling reachability and confusion.
     * @param session the current game session
     * @param player the player attacking
     * @param monster the monster being attacked
     * @param reachable whether the monster can be reached for attack
     * @param stumbled whether the player is confused and stumbled
     * @param cost the action cost of the attempted attack
     * @return The result of the attack attempt, including action cost and success message.
     */
    private static CommandResult bumpAttack(GameSession session, Player player, Monster monster,
                                            boolean reachable, boolean stumbled, int cost) {
        if (!reachable) {
            return stumbled ? CommandResult.acted(cost, "You stumble about in confusion.")
                    : CommandResult.rejected("You can't reach " + monster.object() + " from here.");
        }
        Combat.attack(session, player, monster, false);
        return CommandResult.acted(player.attackCost());
    }

    /**
     * Handles player movement onto different terrain types, including doors and locked vaults.
     * @param session the current game session
     * @param player the player moving
     * @param floor the current floor of the game
     * @param from the starting position of the player
     * @param target the target position to move to
     * @param actual the actual direction of movement
     * @param stumbled whether the player is confused and stumbled
     * @param cost the action cost of moving
     * @return The result of the movement attempt, including any messages or rejections.
     */
    private static CommandResult moveOnTerrain(GameSession session, Player player, Floor floor,
                                               Position from, Position target, Direction actual,
                                               boolean stumbled, int cost) {
        if (!floor.isInBounds(target)) {
            return CommandResult.rejected("You can't go that way.");
        }
        Terrain terrain = floor.terrainAt(target);
        if (terrain == Terrain.DOOR_CLOSED) {
            return openDoor(session, floor, target, actual, cost);
        }
        if (terrain == Terrain.DOOR_LOCKED) {
            if (stumbled) {
                return CommandResult.acted(cost, "You stumble into a locked door.");
            }
            if (actual.isDiagonal()) {
                return CommandResult.rejected("You can't reach the door from that angle.");
            }
            return unlock(session, player, floor, target, cost);
        }
        if (!floor.canStep(from, actual, false)) {
            if (stumbled) {
                return CommandResult.acted(cost, "You stumble into the " + terrain.description() + ".");
            }
            if (terrain.isPassable()) {
                return CommandResult.rejected("You can't squeeze through diagonally there.");
            }
            return CommandResult.rejected("There is a " + terrain.description() + " in the way.");
        }

        session.moveCreature(player, target);
        if (terrain == Terrain.WATER) {
            cost += GameRules.WATER_EXTRA_COST;
        }
        String message = stumbled ? "You stumble in confusion." : arrivalMessage(terrain);
        return CommandResult.acted(cost, message);
    }

    /**
     * Attempts to unlock a locked vault door using the player's keys.
     * @param session the current game session
     * @param player the player attempting to unlock the door
     * @param floor the floor containing the door
     * @param door the position of the locked door
     * @param cost the action cost of unlocking
     * @return The result of the unlock attempt, indicating success or failure with messages.
     */
    private static CommandResult unlock(GameSession session, Player player, Floor floor, Position door, int cost) {
        for (KeyItem key : player.inventory().ofType(KeyItem.class)) {
            if (key.opens(floor.depth()) && !key.isMaster()) {
                player.inventory().removeOne(key);
                return openVault(session, floor, door, cost, "You unlock the vault door. The key stays stuck in the lock.");
            }
        }
        for (KeyItem key : player.inventory().ofType(KeyItem.class)) {
            if (key.isMaster()) {
                return openVault(session, floor, door, cost, "Your master key turns smoothly in the lock.");
            }
        }
        if (!player.inventory().ofType(KeyItem.class).isEmpty()) {
            return CommandResult.rejected("The door is locked, and none of your keys fit.");
        }
        return CommandResult.rejected("The door is locked. Somewhere on this floor there must be a key.");
    }

    /**
     * Opens the vault door and updates the game state accordingly.
     * @param session the current game session
     * @param floor the floor containing the vault door
     * @param door the position of the vault door
     * @param cost the action cost to open the vault
     * @param text the message to display upon opening
     * @return The result of opening the vault door with an action message.
     */
    private static CommandResult openVault(GameSession session, Floor floor, Position door, int cost, String text) {
        floor.setTerrain(door, Terrain.DOOR_OPEN);
        session.quests().onVaultUnlocked();
        session.publish(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, door, floor.depth()));
        return CommandResult.acted(cost, text);
    }

    /**
     * Opens a closed door if reachable and updates the game state.
     * @param session the current game session
     * @param floor the floor containing the door
     * @param door the position of the door to open
     * @param dir the direction from which the door is approached
     * @param cost the action cost to open the door
     * @return The result of the door opening action including success or rejection message.
     */
    private static CommandResult openDoor(GameSession session, Floor floor, Position door, Direction dir, int cost) {
        if (dir.isDiagonal()) {
            return CommandResult.rejected("You can't reach the door from that angle.");
        }
        floor.setTerrain(door, Terrain.DOOR_OPEN);
        session.publish(new GameEvent(GameEvent.Type.DOOR_CHANGED, null, door, floor.depth()));
        return CommandResult.acted(cost, "You open the door.");
    }

    /**
     * Generates an arrival message based on the terrain the player has moved onto.
     * @param terrain the terrain type at the arrival position
     * @return A message describing the terrain on arrival, or null if none applies.
     */
    private static String arrivalMessage(Terrain terrain) {
        switch (terrain) {
            case STAIRS_DOWN:
                return "A staircase leads down from here.";
            case STAIRS_UP:
                return "A staircase leads up from here.";
            case ALTAR:
                return "You stand before an old stone altar.";
            default:
                return null;
        }
    }
}
