package edu.towson.cosc442.halls7800.quest;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class LostRequirementsTest {

    private final GameSession game = new GameSession(1L, new FixedFloorSource()
            .add("Hub", "#######", "#@...>#", "#######"), "Tester");
    private final Npc archivist = new Npc(Npc.Role.ARCHIVIST, new Position(2, 1));
    private final Quest quest = game.quests().get(Quest.Id.LOST_REQUIREMENTS);
    private final Inventory pack = game.player().inventory();

    @BeforeEach
    /**
     * Starts the quest by initiating conversation with the archivist and asserting the quest is active.
     */
    void startQuest() {
        talkToArchivist();
        assertEquals(Quest.State.ACTIVE, quest.state());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    /**
     * Tests that having fewer than three quest pages reflects accurate progress without awarding rewards.
     * @param count The count of quest pages collected, fewer than three.
     */
    void fewerThanThreePagesShowActualProgressWithoutRewards(int count) {
        collectPages(count);
        int startingGold = game.player().gold();
        List<Item> startingItems = List.copyOf(pack.items());

        String dialogue = talkToArchivist();

        assertAll(
                () -> assertTrue(dialogue.contains("You have " + count + " of 3 pages"), dialogue),
                () -> assertEquals(count, quest.progress()),
                () -> assertEquals(Quest.State.ACTIVE, quest.state()),
                () -> assertEquals(count, pagesInPack()),
                () -> assertEquals(startingItems, pack.items()),
                () -> assertEquals(startingGold, game.player().gold()),
                () -> assertEquals(0, refactoringScrollsIn(pack.items())),
                () -> assertEquals(0, refactoringScrollsIn(itemsAtPlayer())),
                () -> assertFalse(game.identification().isKnown(Scroll.Kind.REFACTORING)));
    }

    @Test
    /**
     * Tests that collecting exactly three pages completes the quest and awards gold and a refactoring scroll.
     */
    void exactlyThreeStackedPagesCompleteQuestAndAwardGoldAndScroll() {
        Item dagger = new Weapon(Weapon.Kind.DAGGER, 0, true);
        assertTrue(pack.add(dagger));
        collectPages(3);
        assertEquals(1, pack.ofType(QuestItem.class).size());
        assertEquals(3, pagesInPack());
        int startingGold = game.player().gold();

        assertReady();
        talkToArchivist();

        assertAll(
                () -> assertEquals(Quest.State.COMPLETED, quest.state()),
                () -> assertEquals(0, pagesInPack()),
                () -> assertTrue(pack.contains(dagger)),
                () -> assertEquals(1, dagger.quantity()),
                () -> assertEquals(startingGold + 100, game.player().gold()),
                () -> assertEquals(1, refactoringScrollsIn(pack.items())),
                () -> assertEquals(0, refactoringScrollsIn(itemsAtPlayer())),
                () -> assertTrue(game.identification().isKnown(Scroll.Kind.REFACTORING)));
    }

    @Test
    /**
     * Tests that having more than three pages leaves surplus pages and drops rewards if inventory is full after completion.
     */
    void moreThanThreePagesLeaveSurplusAndDropRewardIfPackRemainsFull() {
        collectPages(4);
        while (pack.items().size() < pack.capacity()) {
            assertTrue(pack.add(new Weapon(Weapon.Kind.DAGGER, 0, true)));
        }
        int startingGold = game.player().gold();

        assertReady();
        String dialogue = talkToArchivist();

        assertAll(
                () -> assertEquals(Quest.State.COMPLETED, quest.state()),
                () -> assertEquals(1, pagesInPack()),
                () -> assertEquals(pack.capacity(), pack.items().size()),
                () -> assertEquals(startingGold + 100, game.player().gold()),
                () -> assertEquals(0, refactoringScrollsIn(pack.items())),
                () -> assertEquals(1, refactoringScrollsIn(itemsAtPlayer())),
                () -> assertTrue(game.identification().isKnown(Scroll.Kind.REFACTORING)),
                () -> assertTrue(dialogue.contains("set at your feet"), dialogue));
    }

    @Test
    /**
     * Tests that once the quest is completed, it cannot consume more pages or grant additional rewards.
     */
    void completedQuestCannotConsumeMorePagesOrAwardRewardsAgain() {
        collectPages(3);
        talkToArchivist();
        assertEquals(Quest.State.COMPLETED, quest.state());
        int rewardedGold = game.player().gold();
        assertEquals(1, refactoringScrollsIn(pack.items()));

        collectPages(3);
        String dialogue = talkToArchivist();

        assertAll(
                () -> assertTrue(dialogue.contains("requirements are safe"), dialogue),
                () -> assertEquals(Quest.State.COMPLETED, quest.state()),
                () -> assertEquals(3, quest.progress()),
                () -> assertEquals(3, pagesInPack()),
                () -> assertEquals(rewardedGold, game.player().gold()),
                () -> assertEquals(1, refactoringScrollsIn(pack.items())),
                () -> assertEquals(0, refactoringScrollsIn(itemsAtPlayer())));
    }

    /**
     * Asserts that the quest progress is three and the quest state is READY.
     */
    private void assertReady() {
        assertAll(
                () -> assertEquals(3, quest.progress()),
                () -> assertEquals(Quest.State.READY, quest.state()));
    }

    /**
     * Adds the specified number of requirements pages to the player's inventory and updates quests.
     * @param count The number of requirements pages to collect.
     */
    private void collectPages(int count) {
        for (int i = 0; i < count; i++) {
            assertTrue(pack.add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1)));
        }
        game.quests().update(game);
    }

    /**
     * Returns the total quantity of requirements pages currently in the player's inventory.
     * @return The total count of requirements pages in the pack.
     */
    private int pagesInPack() {
        return pack.ofType(QuestItem.class).stream()
                .filter(item -> item.kind() == QuestItem.Kind.REQUIREMENTS_PAGE)
                .mapToInt(Item::quantity)
                .sum();
    }

    /**
     * Initiates a conversation with the archivist NPC and returns their dialogue response.
     * @return The dialogue string returned from talking to the archivist.
     */
    private String talkToArchivist() {
        return Conversations.talk(game, archivist);
    }

    /**
     * Returns a list of items located at the player's current position.
     * @return A list of items present at the player's position.
     */
    private List<Item> itemsAtPlayer() {
        return game.itemsAt(game.player().position());
    }

    /**
     * Counts the total quantity of refactoring scrolls within the provided list of items.
     * @param items The list of items to search for refactoring scrolls.
     * @return The quantity of refactoring scrolls found in the list.
     */
    private static int refactoringScrollsIn(List<Item> items) {
        return items.stream()
                .filter(item -> item instanceof Scroll scroll && scroll.kind() == Scroll.Kind.REFACTORING)
                .mapToInt(Item::quantity)
                .sum();
    }
}
