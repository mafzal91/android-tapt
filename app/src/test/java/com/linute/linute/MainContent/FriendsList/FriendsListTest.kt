package com.linute.linute.MainContent.FriendsList

import android.graphics.Color
import android.graphics.Rect
import androidx.fragment.app.Fragment
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.MainContent.FindFriends.FindFriendsChoiceFragment
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.PeopleRobot
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.ModesDisabled
import com.linute.linute.SquareCamera.CameraActivity
import com.linute.linute.UtilsAndHelpers.FakePictures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The people who follow someone, and the ones they follow. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class FriendsListTest {

    @get:Rule(order = 0)
    val server = FakeServer()

    @get:Rule(order = 1)
    val pictures = FakePictures()

    @get:Rule(order = 2)
    val robot = PeopleRobot(server, pictures)

    /** In the list of followers the user counts, in the other one the owner. */
    private fun friends(vararg numbers: Int) = friends(numbers.toList())

    private fun friends(numbers: Iterable<Int>) = numbers.joinToString(prefix = """{"activities":[""", postfix = "]}") {
        """{"user":{"id":"u$it","fullName":"User $it","profileImage":"user$it.jpg"},
            "owner":{"id":"o$it","fullName":"Owner $it","profileImage":"owner$it.jpg"}}"""
    }

    private fun open(owner: String = "me") = robot.open(FriendsListHolder.newInstance(owner))

    private fun users(numbers: Iterable<Int>) = numbers.map { "User $it" }

    // What is asked for

    @Test
    fun myPageHasBothLists() {
        server.answerTo("action[0]=follower", 200, friends(1, 2))
        server.answerTo("action[0]=following", 200, friends(3))
        open()
        assertEquals(
            listOf("{action[0]=follower, limit=25, owner=me, skip=0}", "{action[0]=following, limit=25, owner=me, skip=0}"),
            server.sentTo("activities").sorted(),
        )
        assertEquals(listOf("Followers*", "Following"), robot.tabNames())
        assertEquals("Followers", robot.title())
        assertEquals(listOf("User 1", "User 2"), robot.people())

        robot.tapTab("Following")
        assertEquals(listOf("Followers", "Following*"), robot.tabNames())
        assertEquals("Following", robot.title())
        assertEquals(listOf("Owner 3"), robot.people())
        robot.tapTab("Followers")
        assertEquals("Followers", robot.title())
        robot.nextTab()
        assertEquals("Following", robot.title())
        assertEquals(listOf("Followers", "Following*"), robot.tabNames())
        assertEquals(emptyList<String>(), server.sentTo("activities"))
    }

    @Test
    fun thePageOfSomeoneElseHasOnlyTheFollowers() {
        server.answerTo("activities", 200, friends(1))
        open("you")
        assertEquals(listOf("{action[0]=follower, limit=25, owner=you, skip=0}"), server.sentTo("activities"))
        assertEquals(emptyList<String>(), robot.tabNames())
        assertEquals("Followers", robot.title())
        robot.nextTab()
        assertEquals("Followers", robot.title())
        assertEquals(listOf("User 1"), robot.people())
    }

    // The people

    @Test
    fun aTapOpensTheProfile() {
        server.answerTo("action[0]=follower", 200, friends(1, 2))
        server.answerTo("action[0]=following", 200, friends(3))
        open()
        robot.tap(robot.row("User 2"))
        assertProfile("User 2", "u2")
        robot.back()
        robot.nextTab()
        robot.tap(robot.row("Owner 3"))
        assertProfile("Owner 3", "o3")
    }

    private fun assertProfile(name: String, id: String) {
        val profile = robot.page() as TaptUserProfileFragment
        assertEquals(setOf(name, id), profile.requireArguments().run { keySet().map { get(it) } }.filterIsInstance<String>().toSet())
    }

    @Test
    fun someoneTheServerLeavesOutHasNoName() {
        server.answerTo("activities", 200, """{"activities":[{"user":{"fullName":"No id"}},{}]}""")
        open("you")
        assertEquals("No id", robot.people().first())
        val page = robot.page()
        robot.tap(robot.row("No id"))
        assertSame(page, robot.page())
    }

    @Test
    fun picturesAreRoundAndGrayUntilTheyAreThere() {
        pictures.colors["user1.jpg"] = Color.RED
        server.answerTo("activities", 200, friends(1, 2))
        open("you")
        robot.waitFor { pictures.names().toSet() == setOf("user1.jpg", "user2.jpg") }
        assertTrue(pictures.asked.any { it.endsWith("/profiles/original/user1.jpg") })
        val red = robot.picture("User 1")
        robot.waitFor { robot.color(red.centerX(), red.centerY()) == "FFFF0000" }
        assertEquals("FFFFFFFF", robot.color(red.left + 2, red.top + 2))
        assertEquals("FFD3D6DB", robot.color(red.centerX(), red.top + 1)) // the border
        val gray = robot.picture("User 2")
        assertEquals("FFD3D6DB", robot.color(gray.centerX(), gray.centerY()))
        assertEquals("FFFFFFFF", robot.color(gray.left + 2, gray.top + 2))
    }

    @Test
    fun aPictureIsAskedForAgainOnlyAfterMineChanged() {
        pictures.colors["user1.jpg"] = Color.RED
        server.answerTo("activities", 200, friends(1))
        open("you")
        robot.waitFor { pictures.names().size == 1 }
        val place = robot.picture("User 1")
        robot.waitFor { robot.color(place.centerX(), place.centerY()) == "FFFF0000" }
        fun again() {
            robot.main.addFragmentToContainer(FriendsListHolder.newInstance("you"))
            robot.answers()
            robot.waitFor { robot.color(place.centerX(), place.centerY()) == "FFFF0000" }
        }
        again()
        assertEquals(1, pictures.names().size)
        FakeServer.preferences().edit().putString("imageSigniture", "new").commit()
        again()
        assertEquals(2, pictures.names().size)
    }

    // More of them

    @Test
    fun moreComeWhenTheEndIsNear() {
        server.answerTo("skip=0", 200, friends(1..25))
        val second = server.lateAnswerTo("skip=25", 200, friends(26..50))
        server.answerTo("skip=50", 200, friends(51..53))
        open("you")
        assertEquals(1, server.sentTo("activities").size)
        robot.scrollToTheEnd()
        assertEquals(listOf("{action[0]=follower, limit=25, owner=you, skip=25}"), server.sentTo("activities"))
        assertEquals("User 25", robot.people().last())
        assertTrue(robot.hasSmallWheel())
        assertNull(robot.reload())

        second.countDown()
        robot.answers()
        assertEquals("the list stays where it is", users(17..25), robot.people().filter { it in users(17..25) })
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(listOf("{action[0]=follower, limit=25, owner=you, skip=50}"), server.sentTo("activities"))
        robot.scrollToTheEnd()
        assertEquals("User 53", robot.people().last())
        assertFalse(robot.hasSmallWheel())
        assertEquals(emptyList<String>(), server.sentTo("activities"))
    }

    @Test
    fun withoutAConnectionMoreComeWithReload() = failsToLoadMore(0, "", PeopleRobot.NO_CONNECTION)

    @Test
    fun afterAServerErrorMoreComeWithReload() = failsToLoadMore(500, "{}", PeopleRobot.SERVER_ERROR)

    @Test
    fun afterAnUnreadableAnswerMoreComeWithReload() = failsToLoadMore(200, "{}", PeopleRobot.SERVER_ERROR)

    private fun failsToLoadMore(status: Int, answer: String, toast: String) {
        server.answerTo("skip=0", 200, friends(1..25))
        server.answerTo("skip=25", status, answer)
        open("you")
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(toast, robot.toast())
        robot.scrollToTheEnd()
        assertFalse(robot.hasSmallWheel())
        assertEquals(2, server.sentTo("activities").size)

        val more = server.lateAnswerTo("skip=25", 200, friends(26, 27))
        robot.tap(robot.reload()!!)
        assertTrue(robot.hasSmallWheel())
        assertNull(robot.reload())
        more.countDown()
        robot.answers()
        robot.scrollToTheEnd()
        assertEquals("User 27", robot.people().last())
        assertEquals(1, server.sentTo("activities").size)
    }

    // None of them

    @Test
    fun withoutFollowersICanMakeAPost() {
        server.answerTo("activities", 200, friends())
        open()
        assertEquals(listOf("You don't have any followers", "Try making a post"), robot.words())
        robot.tapWords("Try making a post")
        val started = shadowOf(robot.main).nextStartedActivityForResult
        assertEquals(CameraActivity::class.java.name, started.intent.component!!.className)
        assertEquals(MainActivity.PHOTO_STATUS_POSTED, started.requestCode)
        assertEquals(CameraActivity.SEND_POST, started.intent.getIntExtra(CameraActivity.EXTRA_RETURN_TYPE, -1))
        assertNotNull(started.intent.extras!!.get(CameraActivity.EXTRA_CAMERA_TYPE))
        assertNotNull(started.intent.extras!!.get(CameraActivity.EXTRA_POST_OPTIONS))
    }

    @Test
    fun whoMayNotPostIsToldSo() {
        val modes = ModesDisabled.getInstance()
        modes.realPosts = true
        modes.anonPosts = true
        try {
            server.answerTo("activities", 200, friends())
            open()
            shadowOf(robot.main).clearNextStartedActivities()
            robot.tapWords("Try making a post")
            assertEquals("You have been banned from posting content", robot.toast())
            assertNull(shadowOf(robot.main).nextStartedActivity)
        } finally {
            modes.realPosts = false
            modes.anonPosts = false
        }
    }

    @Test
    fun whoFollowsNobodyCanLookForFriends() {
        server.answerTo("activities", 200, friends())
        open()
        robot.nextTab()
        assertEquals(listOf("You're not following anyone", "Look for friends"), robot.words())
        robot.tapWords("Look for friends")
        assertTrue(robot.page() is FindFriendsChoiceFragment)
        assertEquals("back", robot.navigationIcon())
    }

    @Test
    fun someoneElseWithoutFollowers() {
        server.answerTo("activities", 200, friends())
        open("you")
        assertEquals(listOf("No results found"), robot.words())
    }

    // Something goes wrong

    @Test
    fun withoutAConnectionATapOnTheEmptyPlaceTriesAgain() {
        server.answerTo("activities", 0, "")
        open("you")
        assertEquals(PeopleRobot.NO_CONNECTION, robot.toast())
        triesAgain()
    }

    /** Nothing is said then. */
    @Test
    fun afterAServerErrorATapOnTheEmptyPlaceTriesAgain() {
        server.answerTo("activities", 500, "{}")
        open("you")
        assertNull(robot.toast())
        triesAgain()
    }

    private fun triesAgain() {
        assertEquals(emptyList<String>(), robot.words())
        assertEquals(emptyList<String>(), robot.people())
        assertNull(robot.wheel())
        assertEquals(1, server.sentTo("activities").size)
        val late = server.lateAnswerTo("activities", 200, friends(1, 2))
        robot.tap(hiddenPlace())
        assertNotNull(robot.wheel())
        late.countDown()
        robot.answers()
        assertEquals(listOf("User 1", "User 2"), robot.people())
        assertEquals(1, server.sentTo("activities").size)
        // It stays there, above the list. Everyone is added once more, as it has always been
        robot.tap(hiddenPlace())
        robot.answers()
        assertEquals(listOf("User 1", "User 2", "User 1", "User 2"), robot.people())
    }

    /** As it has always been: both load, so everyone is there twice, and the next 25 are left out. */
    @Test
    fun twoQuickTapsAddEveryoneTwice() {
        server.answerTo("activities", 0, "")
        open("you")
        server.sentTo("activities")
        val late = server.lateAnswerTo("skip=0", 200, friends(1..25))
        server.answerTo("skip=50", 200, friends(51..53))
        repeat(2) { robot.tap(hiddenPlace()) }
        late.countDown()
        robot.answers()
        assertEquals(2, server.sentTo("activities").size)
        robot.scrollToTheEnd()
        robot.answers()
        assertEquals(listOf("{action[0]=follower, limit=25, owner=you, skip=50}"), server.sentTo("activities"))
    }

    /** 100dp wide and high, 64dp below the bar, in the middle. */
    private fun hiddenPlace() = robot.barPlace().run {
        val dp = robot.main.resources.displayMetrics.density
        Rect(centerX() - (49 * dp).toInt(), bottom + (66 * dp).toInt(), centerX() + (49 * dp).toInt(), bottom + (162 * dp).toInt())
    }

    @Test
    fun theEmptyPlaceIsNotWider() {
        server.answerTo("activities", 0, "")
        open("you")
        server.sentTo("activities")
        val place = hiddenPlace()
        fun tapAt(x: Int, y: Int) = robot.tap(Rect(x, y, x, y))
        for ((x, y) in listOf(place.left - 15 to place.centerY(), place.right + 15 to place.centerY(), place.centerX() to place.top - 15, place.centerX() to place.bottom + 15)) tapAt(x, y)
        assertEquals(emptyList<String>(), server.sentTo("activities"))
        for ((x, y) in listOf(place.left to place.top, place.right to place.bottom)) {
            tapAt(x, y)
            robot.answers()
        }
        assertEquals(2, server.sentTo("activities").size)
    }

    @Test
    fun anUnreadableAnswerLeavesThePageEmpty() {
        server.answerTo("activities", 200, "{}")
        open("you")
        assertEquals(PeopleRobot.SERVER_ERROR, robot.toast())
        assertEquals(emptyList<String>(), robot.words())
        assertNull(robot.wheel())
        server.sentTo("activities")
        robot.tap(hiddenPlace())
        assertEquals(emptyList<String>(), server.sentTo("activities"))
    }

    /** As it has always been: it says so after no answer, too. */
    @Test
    fun comingBackAfterNoConnectionItSaysThatThereIsNobody() {
        server.answerTo("activities", 0, "")
        open("you")
        robot.main.addFragmentToContainer(Fragment())
        robot.settle()
        robot.back()
        assertEquals(listOf("No results found"), robot.words())
        server.sentTo("activities")
        robot.tap(hiddenPlace())
        assertEquals(emptyList<String>(), server.sentTo("activities"))
    }

    // Coming and going

    @Test
    fun theListIsKeptWhileAProfileIsOpen() {
        server.answerTo("skip=0", 200, friends(1..25))
        server.answerTo("skip=25", 200, friends(26..30))
        open("you")
        robot.scrollToTheEnd()
        robot.answers()
        robot.scrollToTheEnd()
        val before = robot.people()
        val place = robot.row("User 28")
        robot.tap(place)
        robot.answers()
        server.sentTo("activities")
        robot.back()
        assertEquals(before, robot.people())
        assertEquals(place, robot.row("User 28"))
        assertEquals(emptyList<String>(), server.sentTo("activities"))
    }

    @Test
    fun theOpenTabIsKeptWhileAProfileIsOpen() {
        server.answerTo("activities", 200, friends(1))
        open()
        robot.nextTab()
        robot.tap(robot.row("Owner 1"))
        robot.back()
        assertEquals(listOf("Followers", "Following*"), robot.tabNames())
        assertEquals("Following", robot.title())
        assertEquals(listOf("Owner 1"), robot.people())
    }

    @Test
    fun theWheelTurnsUntilTheAnswerIsThere() {
        val late = server.lateAnswerTo("activities", 200, friends(1))
        robot.start()
        robot.main.addFragmentToContainer(FriendsListHolder.newInstance("you"))
        robot.settle()
        assertEquals("[435,567][644,776]", robot.wheel()!!.toShortString())
        assertEquals(emptyList<String>(), robot.words())
        late.countDown()
        robot.answers()
        assertNull(robot.wheel())
    }

    @Test
    fun anAnswerAfterThePageIsGoneDoesNothing() {
        val late = server.lateAnswerTo("activities", 0, "")
        robot.start()
        robot.main.addFragmentToContainer(FriendsListHolder.newInstance("me"))
        robot.settle()
        robot.back()
        late.countDown()
        robot.answers()
        assertNull(robot.toast())
    }

    @Test
    fun theArrowClosesThePage() {
        server.answerTo("activities", 200, friends(1))
        open()
        assertEquals("back", robot.navigationIcon())
        robot.tapNavigation()
        assertFalse(robot.page() is FriendsListHolder)
    }

    // Where everything is

    private fun places() = listOf(robot.barPlace(), robot.row("User 2"), robot.picture("User 2")).joinToString { it.toShortString() }

    @Test
    fun placesOnAPhone() {
        server.answerTo("activities", 200, friends(1..3))
        open()
        assertEquals("[0,0][1080,154], [0,452][1080,618], [44,480][154,590]", places())
    }

    @Test
    fun placesWithALargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        server.answerTo("activities", 200, friends(1..3))
        open()
        assertEquals("[0,0][1080,154], [0,477][1080,668], [44,505][154,615]", places())
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-port-hdpi")
    fun placesOnASmallPhone() {
        server.answerTo("activities", 200, friends(1..3))
        open()
        assertEquals("[0,0][480,84], [0,246][480,336], [24,261][84,321]", places())
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun placesOnATablet() {
        server.answerTo("activities", 200, friends(1..3))
        open()
        assertEquals("[0,0][1600,128], [0,344][1600,464], [32,364][112,444]", places())
    }
}
