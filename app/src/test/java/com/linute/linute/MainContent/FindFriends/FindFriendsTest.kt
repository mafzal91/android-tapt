package com.linute.linute.MainContent.FindFriends

import android.graphics.Color
import androidx.drawerlayout.widget.DrawerLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.MainContent.Chat.ChatFragment
import com.linute.linute.MainContent.Chat.User
import com.linute.linute.MainContent.EventBuses.NotificationEvent
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.PeopleRobot
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.UtilsAndHelpers.FakePictures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class FindFriendsTest {

    @get:Rule(order = 0)
    val server = FakeServer()

    @get:Rule(order = 1)
    val pictures = FakePictures()

    @get:Rule(order = 2)
    val robot = PeopleRobot(server, pictures)

    private fun found(vararg numbers: Int, next: Int = 25, isLast: Boolean = true) = found(numbers.toList(), next, isLast)

    /** Everyone with an even number is followed already. */
    private fun found(numbers: Iterable<Int>, next: Int = 25, isLast: Boolean = true) =
        numbers.joinToString(prefix = """{"skip":$next,"limit":30,"lastRequest":$isLast,"friends":[""", postfix = "]}") {
            val friend = if (it % 2 == 0) ""","friend":{"user":"id$it"}""" else ""
            """{"id":"id$it","firstName":"Jo","lastName":"Number $it","profileImage":"$it.jpg","college":{"name":"College $it"}$friend}"""
        }

    private fun open(fromMenu: Boolean = false) = robot.open(FindFriendsChoiceFragment.newInstance(fromMenu))

    private fun asked() = server.sentTo("friends/search")

    private fun people(vararg numbers: Int) = numbers.map { "Jo Number $it, College $it" }

    private fun pass(ms: Long) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)

    private fun search(text: String) {
        robot.type(text)
        robot.answers()
    }

    // The lists

    @Test
    fun bothListsAreThereFromTheStart() {
        server.answerTo("friends/search", 200, found(1, 2))
        server.answerTo("college=campus", 200, found(3))
        open()
        assertEquals(listOf("{filters={college=campus, fullName=}, skip=0}", "{filters={fullName=}, skip=0}"), asked().sorted())
        assertEquals(listOf("Name*", "Campus"), robot.tabNames())
        assertEquals(people(1, 2), robot.people())
        robot.tapTab("Campus")
        assertEquals(listOf("Name", "Campus*"), robot.tabNames())
        assertEquals(people(3), robot.people())
        robot.tapTab("Name")
        robot.nextTab()
        assertEquals(people(3), robot.people())
        assertEquals(emptyList<String>(), asked())
    }

    @Test
    fun aTapOpensTheProfile() {
        server.answerTo("friends/search", 200, found(1, 2))
        open()
        robot.tap(robot.row("Jo Number 2"))
        val profile = robot.page() as TaptUserProfileFragment
        assertEquals("Jo Number 2", profile.requireArguments().getString("NAME"))
        assertEquals("id2", profile.requireArguments().getString("TAPT"))
    }

    @Test
    fun picturesAreRoundAndGrayUntilTheyAreThere() {
        pictures.colors["1.jpg"] = Color.RED
        server.answerTo("friends/search", 200, found(1, 2))
        server.answerTo("college", 200, found())
        open()
        robot.waitFor { pictures.names().toSet() == setOf("1.jpg", "2.jpg") }
        val red = robot.picture("Jo Number 1")
        robot.waitFor { robot.color(red.centerX(), red.centerY()) == "FFFF0000" }
        assertEquals("FFFFFFFF", robot.color(red.left + 2, red.top + 2))
        assertEquals("FFD3D6DB", robot.color(red.centerX(), red.top + 1)) // the border
        val gray = robot.picture("Jo Number 2")
        assertEquals("FFD3D6DB", robot.color(gray.centerX(), gray.centerY()))
    }

    // Following

    @Test
    fun plusFollowsSomeone() {
        server.answerTo("friends/search", 200, found(1, 2))
        open()
        assertEquals("add", robot.button("Jo Number 1"))
        assertEquals("message", robot.button("Jo Number 2"))
        val late = server.lateAnswerTo("user=id1", 200, "{}")
        robot.tapButton("Jo Number 1")
        assertEquals("before the answer", "message", robot.button("Jo Number 1"))
        assertEquals(listOf("{user=id1}"), server.sentTo("friends"))
        late.countDown()
        robot.answers()
        assertEquals("message", robot.button("Jo Number 1"))
        assertNull(robot.toast())
        assertTrue(robot.page() is FindFriendsChoiceFragment)
        robot.tapButton("Jo Number 1")
        assertChat("Jo", "Number 1", "id1")
    }

    @Test
    fun withoutAConnectionNobodyIsFollowed() = failsToFollow(0, PeopleRobot.NO_CONNECTION)

    @Test
    fun afterAServerErrorNobodyIsFollowed() = failsToFollow(500, PeopleRobot.SERVER_ERROR)

    private fun failsToFollow(status: Int, toast: String) {
        server.answerTo("friends/search", 200, found(1, 2))
        open()
        val late = server.lateAnswerTo("user=id1", status, "{}")
        robot.tapButton("Jo Number 1")
        assertEquals("message", robot.button("Jo Number 1"))
        late.countDown()
        robot.answers()
        assertEquals(toast, robot.toast())
        assertEquals("add", robot.button("Jo Number 1"))
        // And it can be tried again
        server.sentTo("friends")
        server.answerTo("user=id1", 200, "{}")
        robot.tapButton("Jo Number 1")
        robot.answers()
        assertEquals(listOf("{user=id1}"), server.sentTo("friends"))
        assertEquals("message", robot.button("Jo Number 1"))
    }

    @Test
    fun whoIsFollowedGetsAMessage() {
        server.answerTo("friends/search", 200, found(1, 2))
        open()
        robot.tapButton("Jo Number 2")
        assertChat("Jo", "Number 2", "id2")
        assertEquals(emptyList<String>(), server.sentTo("friends"))
    }

    @Suppress("DEPRECATION")
    private fun assertChat(first: String, last: String, id: String) {
        val chat = (robot.page() as ChatFragment).requireArguments()
        assertNull(chat.getString("room"))
        val user = chat.getParcelableArrayList<User>("users")!!.single()
        assertEquals(listOf(id, first, last), listOf(user.userId, user.firstName, user.lastName))
    }

    // The search

    @Test
    fun aSearchWaitsForTheLastLetter() {
        server.answerTo("friends/search", 200, found(1, 2))
        open()
        asked()
        val late = server.lateAnswerTo("fullName=An", 200, found(3))
        robot.type("A")
        pass(200)
        robot.type("n")
        pass(270) // typing moves the clock too, by up to a frame
        assertEquals(emptyList<String>(), asked())
        pass(50)
        assertFalse("it is on its way", server.isDone)
        late.countDown()
        robot.answers()
        assertEquals("only in the tab that is open", listOf("{filters={fullName=An}, limit=30, skip=0}"), asked())
        assertEquals(people(3), robot.people())
    }

    @Test
    fun theSearchKeyClosesTheKeyboard() {
        server.answerTo("friends/search", 200, found(1))
        open()
        asked()
        assertFalse(robot.keyboard())
        robot.tap(robot.searchPlace())
        assertTrue(robot.keyboard())
        robot.type("An")
        robot.tapSearchKey()
        assertFalse(robot.keyboard())
        robot.answers()
        assertEquals("and doesn't ask twice", listOf("{filters={fullName=An}, limit=30, skip=0}"), asked())
        robot.tapSearchKey()
        robot.answers()
        assertEquals(emptyList<String>(), asked())
        assertEquals("An", robot.searchText())
    }

    @Test
    fun theSameSearchAgainKeepsTheSearch() {
        server.answerTo("friends/search", 200, found(1))
        open()
        val late = server.lateAnswerTo("fullName=An", 200, found(3))
        asked()
        robot.type("An")
        robot.waitFor { asked().isNotEmpty() }
        robot.tapSearchKey()
        robot.settle()
        late.countDown()
        robot.answers()
        assertEquals(emptyList<String>(), asked())
        assertEquals(people(3), robot.people())
    }

    @Test
    fun withoutWordsTheFirstListIsBack() {
        server.answerTo("friends/search", 200, found(1, 2))
        server.answerTo("fullName=An", 200, found(3))
        open()
        search("An")
        assertEquals(people(3), robot.people())
        asked()
        robot.clear()
        robot.answers()
        assertEquals(people(1, 2), robot.people())
        search("  ")
        assertEquals(people(1, 2), robot.people())
        assertEquals(emptyList<String>(), asked())
    }

    @Test
    fun theOtherTabSearchesWhenItOpens() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 200, found(3))
        open()
        search("An")
        asked()
        robot.nextTab()
        robot.answers()
        assertEquals(listOf("{filters={college=campus, fullName=An}, limit=30, skip=0}"), asked())
        assertEquals(people(3), robot.people())
        robot.tapTab("Name")
        robot.answers()
        assertEquals("it has searched already", emptyList<String>(), asked())
    }

    /** As it has always been. */
    @Test
    fun aTabWithoutAListDoesNotSearchWhenItOpens() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("college", 0, "")
        open()
        search("An")
        asked()
        robot.nextTab()
        robot.answers()
        assertEquals(emptyList<String>(), asked())
        search("a")
        assertEquals(listOf("{filters={college=campus, fullName=Ana}, skip=0}"), asked())
    }

    @Test
    fun anOlderSearchComesTooLate() {
        server.answerTo("friends/search", 200, found(1))
        open()
        val late = server.lateAnswerTo("fullName=A}", 200, found(2))
        server.answerTo("fullName=An", 200, found(3))
        robot.type("A")
        robot.settle()
        robot.type("n")
        robot.settle()
        late.countDown()
        robot.answers()
        assertEquals(people(3), robot.people())
    }

    @Test
    fun aSearchBeforeTheFirstListWins() {
        val late = server.lateAnswerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 200, found(3))
        robot.start()
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.settle()
        robot.type("An")
        robot.waitFor { robot.people() == people(3) }
        late.countDown()
        robot.answers()
        assertEquals(people(3), robot.people())
        robot.clear()
        robot.answers()
        assertEquals(people(1), robot.people())
    }

    @Test
    fun nobodyIsFound() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=zz", 200, found())
        open()
        assertEquals(emptyList<String>(), robot.words())
        search("zz")
        assertEquals(listOf("No results"), robot.words())
        assertEquals(emptyList<String>(), robot.people())
        robot.clear()
        robot.answers()
        assertEquals(emptyList<String>(), robot.words())
    }

    @Test
    fun theKeyboardHasASearchKey() {
        server.answerTo("friends/search", 200, found(1))
        open()
        assertEquals("1 3", robot.keyboardKind())
    }

    // More of them

    @Test
    fun moreComeWhenTheEndIsNear() {
        server.answerTo("friends/search", 200, found(1..25, next = 25, isLast = false))
        server.answerTo("college", 200, found())
        open()
        assertEquals(2, asked().size)
        val second = server.lateAnswerTo("skip=25", 200, found(26..50, next = 50, isLast = false))
        server.answerTo("skip=50", 200, found(51, 52, next = 52))
        robot.scrollToTheEnd()
        assertEquals(setOf("{filters={fullName=}, limit=30, skip=25}"), asked().toSet())
        assertTrue(robot.hasSmallWheel())
        second.countDown()
        robot.answers()
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(setOf("{filters={fullName=}, limit=30, skip=50}"), asked().toSet())
        robot.scrollToTheEnd()
        assertEquals(people(52).single(), robot.people().last())
        assertFalse(robot.hasSmallWheel())
        assertEquals(emptyList<String>(), asked())
        // The first list is the first part again
        search("zz")
        robot.clear()
        robot.answers()
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals("{filters={fullName=}, limit=30, skip=25}", asked()[1])
    }

    @Test
    fun moreOfASearch() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 200, found(1..25, next = 25, isLast = false))
        open()
        search("An")
        asked()
        server.answerTo("fullName=An}, limit=30, skip=25", 200, found(26))
        robot.scrollToTheEnd()
        robot.answers()
        robot.scrollToTheEnd()
        assertEquals(setOf("{filters={fullName=An}, limit=30, skip=25}"), asked().toSet())
        assertEquals(people(26).single(), robot.people().last())
    }

    @Test
    fun withoutAConnectionMoreComeWithReload() = failsToLoadMore(0, "", PeopleRobot.NO_CONNECTION)

    @Test
    fun afterHalfAnAnswerMoreComeWithReload() = failsToLoadMore(FakeServer.BREAKS_OFF, "", PeopleRobot.NO_CONNECTION)

    @Test
    fun afterAServerErrorMoreComeWithReload() = failsToLoadMore(500, "{}", PeopleRobot.SERVER_ERROR)

    @Test
    fun afterAnUnreadableAnswerMoreComeWithReload() = failsToLoadMore(200, "{}", PeopleRobot.SERVER_ERROR)

    private fun failsToLoadMore(status: Int, answer: String, toast: String) {
        server.answerTo("friends/search", 200, found(1..25, next = 25, isLast = false))
        server.answerTo("college", 200, found())
        open()
        server.answerTo("skip=25", status, answer)
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(toast, robot.toast())
        robot.scrollToTheEnd()
        assertFalse(robot.hasSmallWheel())
        asked()
        // It waits for the tap, also after a profile
        robot.scrollToTheTop()
        robot.tap(robot.row("Jo Number 1"))
        robot.answers()
        robot.back()
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(emptyList<String>(), asked())

        val more = server.lateAnswerTo("skip=25", 200, found(26))
        robot.tap(robot.reload()!!)
        assertTrue(robot.hasSmallWheel())
        assertNull(robot.reload())
        more.countDown()
        robot.answers()
        assertEquals(listOf("{filters={fullName=}, limit=30, skip=25}"), asked())
        robot.scrollToTheEnd()
        assertEquals(people(26).single(), robot.people().last())
        assertFalse(robot.hasSmallWheel())
        assertNull(robot.reload())
    }

    @Test
    fun aNewSearchNeedsNoReload() {
        server.answerTo("friends/search", 200, found(1..25, isLast = false))
        open()
        server.answerTo("skip=25", 0, "")
        robot.scrollToTheEnd()
        robot.answers()
        server.answerTo("fullName=An", 200, found(1..25, isLast = false))
        server.answerTo("fullName=An}, limit=30, skip=25", 200, found(26))
        search("An")
        robot.scrollToTheEnd()
        robot.answers()
        robot.scrollToTheEnd()
        assertEquals(people(26).single(), robot.people().last())
    }

    // Something goes wrong

    @Test
    fun withoutAConnectionReloadTriesAgain() = reloads(0, "", PeopleRobot.NO_CONNECTION)

    @Test
    fun afterHalfAnAnswerReloadTriesAgain() = reloads(FakeServer.BREAKS_OFF, "", PeopleRobot.NO_CONNECTION)

    @Test
    fun afterAServerErrorReloadTriesAgain() = reloads(500, "{}", PeopleRobot.SERVER_ERROR)

    @Test
    fun afterAnUnreadableAnswerReloadTriesAgain() = reloads(200, "{}", PeopleRobot.SERVER_ERROR)

    private fun reloads(status: Int, answer: String, toast: String) {
        server.answerTo("friends/search", status, answer)
        open()
        assertEquals(toast, robot.toast())
        assertNull(robot.wheel())
        assertEquals(DID_NOT_LOAD, robot.words())
        asked()
        // It fails once more
        robot.tap(robot.reload()!!)
        robot.answers()
        assertEquals(DID_NOT_LOAD, robot.words())
        assertNull(robot.wheel())
        assertEquals(listOf("{filters={fullName=}, skip=0}"), asked())

        val late = server.lateAnswerTo("friends/search", 200, found(1..5))
        robot.tap(robot.reload()!!)
        assertNotNull(robot.wheel())
        assertEquals(emptyList<String>(), robot.words())
        late.countDown()
        robot.answers()
        assertEquals(people(1, 2, 3, 4, 5), robot.people())
        assertEquals(emptyList<String>(), robot.words())
        assertNull(robot.wheel())
    }

    @Test
    fun theWordsGoWhenASearchWorks() {
        server.answerTo("friends/search", 0, "")
        open()
        server.answerTo("friends/search", 200, found(1..5))
        search("An")
        assertEquals(people(1, 2, 3, 4, 5), robot.people())
        assertEquals(emptyList<String>(), robot.words())
    }

    @Test
    fun reloadSearchesForTheWordInTheField() {
        server.answerTo("friends/search", 0, "")
        open()
        search("An")
        assertEquals(DID_NOT_LOAD, robot.words())
        asked()
        server.answerTo("fullName=An", 200, found(3))
        robot.tap(robot.reload()!!)
        robot.answers()
        assertEquals(listOf("{filters={fullName=An}, skip=0}"), asked())
        assertEquals(people(3), robot.people())
    }

    /** After nobody was found, so nothing else stands on the page. */
    @Test
    fun aSearchThatFailsAfterNobodyWasFound() {
        server.answerTo("friends/search", 200, found())
        open()
        assertEquals(listOf("No results"), robot.words())
        server.answerTo("fullName=An", 0, "")
        search("An")
        assertEquals(DID_NOT_LOAD, robot.words())
    }

    /** The first list is late and fails, after the search has found nobody. */
    @Test
    fun theFirstListThatFailsLateSaysNothingOnThePage() {
        val late = server.lateAnswerTo("friends/search", 0, "")
        server.answerTo("fullName=zz", 200, found())
        robot.start()
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.settle()
        robot.type("zz")
        robot.waitFor { robot.words() == listOf("No results") }
        late.countDown()
        robot.answers()
        assertEquals(listOf("No results"), robot.words())
    }

    @Test
    fun afterASearchTheFirstListStillComes() {
        server.answerTo("friends/search", 0, "")
        open()
        server.answerTo("friends/search", 200, found(1, 2))
        server.answerTo("fullName=An", 200, found(3))
        search("An")
        asked()
        robot.clear()
        robot.answers()
        assertEquals(1, asked().size)
        assertEquals(people(1, 2), robot.people())
        assertNull(robot.wheel())
    }

    @Test
    fun nobodyIsAddedBelowTheResultsOfAClearedSearch() {
        server.answerTo("friends/search", 0, "")
        open()
        server.answerTo("fullName=An", 200, found(1..25, isLast = false))
        search("An")
        robot.clear()
        robot.answers()
        asked()
        server.answerTo("friends/search", 200, found(1..25))
        robot.scrollToTheEnd()
        robot.answers()
        robot.scrollToTheEnd()
        assertEquals(emptyList<String>(), asked())
        assertEquals(people(25).single(), robot.people().last())
        assertFalse(robot.hasSmallWheel())
        // The first list can still be asked for
        robot.tapSearchKey()
        robot.answers()
        assertEquals(1, asked().size)
    }

    @Test
    fun comingBackTheFirstListWaitsUntilTheFieldIsEmpty() {
        server.answerTo("friends/search", 0, "")
        open()
        server.answerTo("friends/search", 200, found(1, 2))
        server.answerTo("fullName=An", 200, found(3))
        search("An")
        robot.tap(robot.row("Jo Number 3"))
        robot.answers()
        asked()
        val late = server.lateAnswerTo("fullName=An", 200, found(3, 4))
        robot.back()
        robot.waitFor { asked().any { "fullName=An" in it } }
        assertEquals("not the first list", people(3), robot.people())
        late.countDown()
        robot.answers()
        assertEquals(people(3, 4), robot.people())
        assertNull(robot.wheel())
        robot.clear()
        robot.answers()
        assertEquals(people(1, 2), robot.people())
    }

    @Test
    fun comingBackAfterNoConnectionItTriesAgain() {
        server.answerTo("friends/search", 0, "")
        open()
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.answers()
        asked()
        robot.back()
        robot.answers()
        assertEquals(2, asked().size)
        assertNull(robot.wheel())
        assertEquals(DID_NOT_LOAD, robot.words())
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.answers()
        server.answerTo("friends/search", 200, found(1))
        robot.back()
        robot.answers()
        assertNull(robot.wheel())
        assertEquals(emptyList<String>(), robot.words())
        assertEquals(people(1), robot.people())
    }

    @Test
    fun aSearchThatFailsKeepsTheList() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 0, "")
        open()
        search("An")
        assertEquals(PeopleRobot.NO_CONNECTION, robot.toast())
        assertEquals(people(1), robot.people())
        assertEquals(emptyList<String>(), robot.words())
    }

    @Test
    fun afterASearchThatFailsTheSameWordCanBeSearchedAgain() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 0, "")
        open()
        search("An")
        asked()
        server.answerTo("fullName=An", 200, found(3))
        robot.tapSearchKey()
        robot.answers()
        assertEquals(listOf("{filters={fullName=An}, limit=30, skip=0}"), asked())
        assertEquals(people(3), robot.people())
    }

    // The keyboard, the menu, coming and going

    @Test
    fun theKeyboardClosesWhenTheListIsDragged() {
        server.answerTo("friends/search", 200, found(1..25))
        open()
        robot.tap(robot.searchPlace())
        assertTrue(robot.keyboard())
        robot.dragList()
        assertFalse(robot.keyboard())
    }

    @Test
    fun theKeyboardClosesWhenThePageDoes() {
        server.answerTo("friends/search", 200, found(1))
        open()
        robot.tap(robot.searchPlace())
        robot.leave()
        assertFalse(robot.keyboard())
        robot.comeBack()
    }

    @Test
    fun fromTheMenuItOpensTheMenu() {
        server.answerTo("friends/search", 200, found(1))
        open(fromMenu = true)
        assertEquals("menu", robot.navigationIcon())
        assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, robot.drawerLock())
        robot.tapNavigation()
        assertTrue(robot.isDrawerOpen())
    }

    @Test
    fun fromAnotherPageItGoesBack() {
        server.answerTo("friends/search", 200, found(1))
        open()
        assertEquals("back", robot.navigationIcon())
        assertEquals(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, robot.drawerLock())
        robot.leave()
        assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, robot.drawerLock())
        robot.comeBack()
        assertEquals(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, robot.drawerLock())
        hear(NotificationEvent.DISCOVER, true)
        assertEquals("back", robot.navigationIcon())
        robot.tapNavigation()
        assertFalse(robot.page() is FindFriendsChoiceFragment)
        assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, robot.drawerLock())
    }

    @Test
    fun theMenuHasADotForSomethingNew() {
        server.answerTo("friends/search", 200, found(1))
        open(fromMenu = true)
        hear(NotificationEvent.ACTIVITY, true)
        assertEquals("menu", robot.navigationIcon())
        hear(NotificationEvent.DISCOVER, true)
        assertEquals("menu with a dot", robot.navigationIcon())
        hear(NotificationEvent.DISCOVER, false)
        assertEquals("menu", robot.navigationIcon())
        // Not while another screen is in front
        robot.leave()
        hear(NotificationEvent.DISCOVER, true)
        robot.comeBack()
        assertEquals("menu", robot.navigationIcon())
    }

    private fun hear(type: Short, isNew: Boolean) {
        NotificationEventBus.getInstance().setNotification(NotificationEvent(type, isNew))
        robot.settle()
    }

    @Test
    fun everythingIsKeptWhileAProfileIsOpen() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 200, found(1..25))
        open()
        search("An")
        robot.scrollToTheEnd()
        val before = robot.people()
        val place = robot.row("Jo Number 24")
        asked()
        robot.tap(place)
        robot.answers()
        robot.back()
        robot.answers()
        assertEquals("An", robot.searchText())
        assertEquals(before, robot.people())
        assertEquals(place, robot.row("Jo Number 24"))
        assertEquals(emptyList<String>(), asked())
        robot.clear()
        robot.answers()
        assertEquals(people(1), robot.people())
    }

    @Test
    fun moreOfTheSameNameComesAfterAProfile() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("fullName=An", 200, found(1..25, isLast = false))
        open()
        search("An")
        robot.tap(robot.row("Jo Number 1"))
        robot.answers()
        robot.back()
        robot.answers()
        asked()
        server.answerTo("skip=25", 200, found(26))
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(listOf("{filters={fullName=An}, limit=30, skip=25}"), asked())
        robot.scrollToTheEnd()
        assertEquals(people(26).single(), robot.people().last())
    }

    @Test
    fun aTapInTheFieldKeepsTheSearch() {
        server.answerTo("friends/search", 200, found(1))
        open()
        val late = server.lateAnswerTo("fullName=An", 200, found(3))
        robot.type("An")
        pass(310)
        robot.tap(robot.searchPlace().apply { right = left + 20 }) // before the first letter
        late.countDown()
        robot.answers()
        assertEquals(people(3), robot.people())
    }

    @Test
    fun theEndOfTheOldListLoadsNothingWhileASearchRuns() {
        server.answerTo("friends/search", 200, found(1..25, isLast = false))
        open()
        asked()
        val late = server.lateAnswerTo("fullName=An", 200, found(30, 31))
        robot.type("An")
        pass(310)
        robot.scrollToTheEnd()
        late.countDown()
        robot.answers()
        assertEquals(people(30, 31), robot.people())
        assertEquals(listOf("{filters={fullName=An}, limit=30, skip=0}"), asked())
    }

    @Test
    fun theOpenTabIsKeptWhileAProfileIsOpen() {
        server.answerTo("friends/search", 200, found(1))
        server.answerTo("college", 200, found(2))
        open()
        robot.nextTab()
        robot.tap(robot.row("Jo Number 2"))
        robot.back()
        assertEquals(listOf("Name", "Campus*"), robot.tabNames())
        assertEquals(people(2), robot.people())
    }

    @Test
    fun anAnswerAfterThePageIsGoneDoesNothing() {
        val late = server.lateAnswerTo("friends/search", 0, "")
        robot.start()
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.settle()
        robot.back()
        late.countDown()
        robot.answers()
        assertNull(robot.toast())
    }

    @Test
    fun aFollowThatFailsAfterThePageIsGoneStillSaysSo() {
        server.answerTo("friends/search", 200, found(1))
        open()
        val late = server.lateAnswerTo("user=id1", 0, "")
        robot.tapButton("Jo Number 1")
        robot.tap(robot.row("Jo Number 1"))
        ShadowToast.reset()
        late.countDown()
        robot.waitFor { robot.toast() != null }
        assertEquals(PeopleRobot.NO_CONNECTION, robot.toast())
        robot.back()
        assertEquals("add", robot.button("Jo Number 1"))
    }

    @Test
    fun theWheelTurnsUntilTheAnswerIsThere() {
        val late = server.lateAnswerTo("friends/search", 200, found(1))
        robot.start()
        robot.main.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        robot.settle()
        assertEquals("[435,1208][644,1417]", robot.wheel()!!.toShortString())
        assertEquals(emptyList<String>(), robot.words())
        late.countDown()
        robot.answers()
        assertNull(robot.wheel())
    }

    // Where everything is

    private fun places(): String {
        server.answerTo("friends/search", 200, found(1, 2, 3))
        open()
        assertNotNull(robot.button("Jo Number 2"))
        return listOf(robot.barPlace(), robot.searchPlace(), robot.row("Jo Number 2"), robot.picture("Jo Number 2"))
            .joinToString { it.toShortString() }
    }

    @Test
    fun placesOnAPhone() {
        assertEquals("[0,0][1080,154], [198,0][1036,154], [0,506][1080,726], [44,550][176,682]", places())
    }

    @Test
    fun placesWithALargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        assertEquals("[0,0][1080,154], [198,0][1036,154], [0,539][1080,759], [44,583][192,715]", places())
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-port-hdpi")
    fun placesOnASmallPhone() {
        assertEquals("[0,0][480,84], [108,0][456,84], [0,276][480,396], [24,300][96,372]", places())
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun placesOnATablet() {
        assertEquals("[0,0][1600,128], [160,0][1536,128], [0,384][1600,544], [32,416][128,512]", places())
    }

    private companion object {
        val DID_NOT_LOAD = listOf("Couldn't load people. Check your connection.", "Reload")
    }
}
