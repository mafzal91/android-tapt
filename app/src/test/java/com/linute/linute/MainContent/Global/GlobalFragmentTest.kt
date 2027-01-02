package com.linute.linute.MainContent.Global

import androidx.drawerlayout.widget.DrawerLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.Chat.RoomsActivityFragment
import com.linute.linute.MainContent.EventBuses.NotificationEvent
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.Global.Articles.ArticleFragment
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.UpdateFragment.UpdatesFragment
import com.linute.linute.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CountDownLatch

/** What Global loads, and where its tiles, cards and icons lead. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class GlobalFragmentTest : GlobalTest() {

    private val tiles = listOf("Hottest", "Friends")
    private val noConnection by lazy { activity.getString(R.string.bad_connection_text) }
    private val serverError by lazy { activity.getString(R.string.error_communicating_server) }

    private fun fill() {
        trends += trend("School", "the first week")
        articles += article("Exams", "Example News", views = 7)
    }

    private fun fillMany(count: Int = 9) {
        trends += (1..count).map { trend("Trend $it") }
    }

    private val all = tiles + listOf("Trends", "School", "the first week", "News", "7", "Exams", "Example News")

    private fun back() {
        robot.back()
        settle()
    }

    // Loading

    @Test
    fun showsTheTrendsAndThenTheNews() {
        fill()
        open()
        assertEquals(all, words())
        assertFalse(isRefreshing())
        assertNull(robot.toast())
    }

    @Test
    fun aListWithNothingInItHasNoHeading() {
        open()
        assertEquals(tiles, words())
    }

    @Test
    fun eachListIsShownAsSoonAsItIsThere() {
        fill()
        val news = CountDownLatch(1)
        start()
        waits["articles"] = news
        choose()
        robot.waitFor { isThere("School") }
        assertEquals(tiles + listOf("Trends", "School", "the first week"), words())
        news.countDown()
        settle()
        assertEquals(all, words())
    }

    /** An old fault: it says so before it knows, and there is no wheel. */
    @Test
    fun saysThatNothingIsTrendingWhileItLoads() {
        fill()
        val answers = CountDownLatch(1)
        start()
        waits["articles"] = answers
        waits["trends"] = answers
        choose()
        assertEquals(listOf(NOTHING), words())
        assertFalse(isRefreshing())
        answers.countDown()
        settle()
        assertEquals(all, words())
    }

    @Test
    fun withoutTrendsTheNewsIsStillThere() {
        fill()
        for (code in listOf(0, 500)) {
            codes["trends"] = code
            open()
            assertEquals("$code", tiles + listOf("News", "7", "Exams", "Example News"), words())
            assertNull("nothing is said", robot.toast())
            robot.close()
        }
    }

    @Test
    fun withoutNewsTheTrendsAreStillThere() {
        fill()
        for (code in listOf(0, 500)) {
            codes["articles"] = code
            open()
            assertEquals("$code", tiles + listOf("Trends", "School", "the first week"), words())
            assertEquals(if (code == 0) noConnection else serverError, robot.toast())
            robot.close()
        }
    }

    @Test
    fun withoutBothNothingIsTrending() {
        fill()
        codes["trends"] = 0
        codes["articles"] = 0
        open()
        assertEquals(listOf(NOTHING), words())
        assertEquals(noConnection, robot.toast())

        codes.clear()
        pull()
        assertEquals(all, words())
    }

    @Test
    fun anAnswerThatCannotBeReadIsAnError() {
        fill()
        bodies["trends"] = "no list"
        bodies["articles"] = "{}"
        open()
        assertEquals(listOf(NOTHING), words())
        assertEquals(serverError, robot.toast())
    }

    @Test
    fun anArticleThatCannotBeReadIsLeftOut() {
        articles += article("Broken").apply { remove("event") }
        articles += article("Exams", views = 7)
        open()
        assertEquals(tiles + listOf("News", "7", "Exams"), words())
    }

    // Pulling down

    @Test
    fun pullingDownLoadsBothAgain() {
        fill()
        open()
        requests.clear()
        trends += trend("New")
        articles.clear()
        pull()
        assertEquals(setOf("trends", "articles"), requests.toSet())
        assertEquals(2, requests.size)
        assertEquals(tiles + listOf("Trends", "School", "the first week", "New"), words())
        assertFalse(isRefreshing())
    }

    @Test
    fun aPullOfNinetyIsEnough() {
        open()
        requests.clear()
        drag(dp(80))
        settle()
        assertEquals(emptyList<String>(), requests)
        drag(dp(90))
        settle()
        assertEquals(2, requests.size)
    }

    @Test
    fun theWheelTurnsUntilBothAreThere() {
        fill()
        open()
        val news = CountDownLatch(1)
        waits["articles"] = news
        trends += trend("New")
        drag(dp(300))
        robot.waitFor { isThere("New") }
        assertTrue(isRefreshing())
        news.countDown()
        settle()
        assertFalse(isRefreshing())
    }

    @Test
    fun whatIsShownStaysWhenPullingDownFails() {
        fill()
        open()
        codes["trends"] = 500
        codes["articles"] = 0
        pull()
        assertEquals(all, words())
        assertEquals(noConnection, robot.toast())
        assertFalse(isRefreshing())
    }

    @Test
    fun aListThatBecameMuchShorterStartsAtItsTop() {
        fillMany(40)
        open()
        repeat(12) { drag(-dp(600)) }
        assertTrue(isThere("Trend 40"))
        trends.subList(12, 40).clear()
        robot.leave()
        robot.comeBack()
        settle()
        assertTrue(isThere("Hottest"))
    }

    // Leaving and coming back

    @Test
    fun comingBackLoadsAgainAndKeepsThePlace() {
        fillMany()
        open()
        drag(-dp(300))
        val place = place("Trend 5")
        val offset = place.top - bar().bottom
        tap(place)
        assertEquals("Trend 5", given()?.title)
        requests.clear()
        val answers = CountDownLatch(1)
        waits["trends"] = answers
        robot.back()
        assertTrue(isRefreshing())
        assertTrue("the bar is back", isBarThere())
        assertEquals(offset, place("Trend 5").top - bar().bottom)
        answers.countDown()
        settle()
        assertEquals(setOf("trends", "articles"), requests.toSet())
        assertEquals(offset, place("Trend 5").top - bar().bottom)
        assertFalse(isRefreshing())
    }

    @Test
    fun returningToTheAppLoadsAgain() {
        fill()
        open()
        requests.clear()
        robot.leave()
        trends += trend("New")
        robot.comeBack()
        settle()
        assertEquals(2, requests.size)
        assertTrue(isThere("New"))
    }

    /** An old fault: after this only pulling down loads the news. */
    @Test
    fun afterNewsThatDidNotLoadComingBackLoadsNothing() {
        fill()
        codes["articles"] = 0
        open()
        codes.clear()
        requests.clear()
        robot.leave()
        robot.comeBack()
        settle()
        assertEquals(emptyList<String>(), requests)
        assertFalse(isThere("News"))
        pull()
        assertEquals(all, words())
    }

    @Test
    fun whatArrivesWhileAnotherPageIsOpenIsThereAfterwards() {
        fill()
        open()
        val answers = CountDownLatch(1)
        waits["trends"] = answers
        waits["articles"] = answers
        trends += trend("New")
        drag(dp(300))
        robot.tap(chat())
        assertSame(RoomsActivityFragment::class.java, shown()!!.javaClass)
        answers.countDown()
        settle()
        waits.clear()
        codes["trends"] = 500 // so it is the old answer that is shown
        back()
        assertTrue(isThere("New"))
    }

    /** Chosen in the menu again it starts anew. */
    @Test
    fun afterAnotherPageOfTheMenuItStartsEmpty() {
        fill()
        open()
        choose(MainActivity.FRAGMENT_INDEXES.FEED)
        settle()
        val answers = CountDownLatch(1)
        waits["trends"] = answers
        waits["articles"] = answers
        choose()
        assertEquals(listOf(NOTHING), words())
        answers.countDown()
        settle()
        assertEquals(all, words())
    }

    // Taps

    @Test
    fun tilesAndTrendsOpenTheirPosts() {
        fill()
        open()
        for ((word, type) in listOf(
            "Hottest" to GlobalChoiceItem.TYPE_HEADER_HOT,
            "Friends" to GlobalChoiceItem.TYPE_HEADER_FRIEND,
            "School" to GlobalChoiceItem.TYPE_TREND,
            "the first week" to GlobalChoiceItem.TYPE_TREND,
        )) {
            tap(place(word))
            assertSame(word, TrendingPostsFragment::class.java, shown()!!.javaClass)
            assertEquals("TREND", shown()!!.tag)
            assertEquals(type, given()!!.type)
            assertEquals(if (type == GlobalChoiceItem.TYPE_TREND) "School" else word, given()!!.title)
            assertEquals(if (type == GlobalChoiceItem.TYPE_TREND) "id of School" else null, given()!!.key)
            back()
        }
    }

    @Test
    fun anArticleOpensInTheApp() {
        fill()
        open()
        tap(place("Exams"))
        assertSame(ArticleFragment::class.java, shown()!!.javaClass)
        assertEquals("id of Exams", given()!!.key)
    }

    @Test
    fun anArticleWithALinkOpensInTheBrowser() {
        articles += article("Exams", "https://example.com/news", showSource = true)
        open()
        while (shadowOf(activity).nextStartedActivity != null) Unit
        tap(place("Exams"))
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
        assertEquals("https://example.com/news", shadowOf(activity).nextStartedActivity.dataString)
    }

    @Test
    fun aHeadingDoesNothing() {
        fill()
        open()
        tap(place("News"))
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
    }

    // The bar

    @Test
    fun theIconsLeadToUpdatesTheChatsAndTheMenu() {
        open()
        tap(bell())
        assertSame(UpdatesFragment::class.java, shown()!!.javaClass)
        back()
        tap(chat())
        assertSame(RoomsActivityFragment::class.java, shown()!!.javaClass)
        back()
        tap(menu())
        assertTrue(robot.views(activity.window.decorView).filterIsInstance<DrawerLayout>().single().run { isDrawerOpen(getChildAt(1)) })
    }

    @Test
    fun theIconsShowHowManyAreNew() {
        counter.setNumOfNewActivities(3)
        open()
        assertEquals("3", numberAt(bell()))
        assertNull(numberAt(chat()))

        hearBadge(activities = 99, messages = 100)
        assertEquals("99", numberAt(bell()))
        assertEquals("+", numberAt(chat()))

        hearBadge(activities = 100, messages = 1)
        assertEquals("+", numberAt(bell()))
        assertEquals("1", numberAt(chat()))

        hearBadge(activities = 0, messages = 0)
        assertNull(numberAt(bell()))
        assertNull(numberAt(chat()))
    }

    @Test
    fun theNumbersAreRightAfterComingBack() {
        open()
        robot.leave()
        counter.setNumOfNewActivities(4)
        counter.setNumMessages(5)
        robot.comeBack()
        settle()
        assertEquals("4", numberAt(bell()))
        assertEquals("5", numberAt(chat()))
    }

    private fun menuIcon() = robot.icon(menu(), "plain" to R.drawable.ic_action_navigation_menu, "news" to R.drawable.nav_icon)

    private fun hearNews(hasNews: Boolean) {
        NotificationEventBus.getInstance().setNotification(NotificationEvent(NotificationEvent.DISCOVER, hasNews))
        settle()
    }

    @Test
    fun theMenuHasADotWhenThereAreNewPosts() {
        open()
        assertEquals("plain", menuIcon())
        hearNews(true)
        assertEquals("news", menuIcon())
        hearNews(false)
        assertEquals("plain", menuIcon())
    }

    @Test
    fun theMenuHasItsDotFromTheStart() {
        counter.setNumOfNewPosts(1)
        open()
        assertEquals("news", menuIcon())
    }

    @Test
    fun theBarGoesAwayWithTheListAndATapOnItLeadsBackToTheTop() {
        fillMany()
        open()
        drag(-dp(300))
        assertFalse(isBarThere())
        assertFalse(isThere("Hottest"))
        drag(dp(100))
        assertTrue(isBarThere())
        assertFalse(isThere("Hottest"))
        tap(bar())
        assertTrue(isThere("Hottest"))
    }

    /** As slow as 40 pixels in a second, and still moving when it lifts. It needs the density of a real phone. */
    @Test
    @Config(qualifiers = "w392dp-h800dp-440dpi")
    fun aVerySlowFingerDoesNotLeaveTheBarHalfOpen() {
        fillMany()
        open()
        val top = robot.screen().top
        drag(-dp(25), ms = 1700)
        assertEquals("less than half away", top, bar().top)
        drag(-dp(50), ms = 3400)
        assertEquals("more than half away", top, bar().bottom)
        drag(dp(25), ms = 1700)
        assertEquals("less than half back", top, bar().bottom)
        drag(dp(50), ms = 3400)
        assertEquals("more than half back", top, bar().top)
    }

    @Test
    fun aShortListAndAnEmptyPageBringTheBarBackToo() {
        for (code in listOf(200, 0)) {
            codes["trends"] = code
            codes["articles"] = code
            open()
            requests.clear()
            drag(-dp(200))
            assertFalse("$code", isBarThere())
            drag(dp(60))
            assertEquals("$code", robot.screen().top, bar().top)
            assertFalse(isRefreshing())
            assertEquals(emptyList<String>(), requests)
            robot.close()
        }
    }

    @Test
    fun choosingItInTheMenuOnceMoreLeadsToTheTop() {
        fillMany()
        open()
        drag(-dp(300))
        assertFalse(isThere("Hottest"))
        requests.clear()
        choose(MainActivity.FRAGMENT_INDEXES.GLOBAL)
        settle()
        assertTrue(isThere("Hottest"))
        assertEquals(emptyList<String>(), requests)
    }

    private companion object {
        const val NOTHING = "Nothing is trending right now"
    }
}
