package com.apps.kinety_mobile

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class DeepLinkBusTest {
    private fun parse(url: String) = DeepLinkBus.parse(url)

    @Test
    fun appLinks() {
        assertEquals(DeepLink.Issue("abc-123"), parse("kinety://app/issue/abc-123"))
        assertEquals(DeepLink.Project("p1"), parse("kinety://app/project/p1"))
        assertEquals(DeepLink.Ticket("tkt_9"), parse("kinety://app/ticket/tkt_9"))
        assertEquals(DeepLink.NewIssue(), parse("kinety://app/new-issue"))
        assertEquals(DeepLink.NewIssue("p7"), parse("kinety://app/new-issue?project=p7"))
        assertEquals(DeepLink.Carion, parse("kinety://app/carion"))
        assertEquals(DeepLink.Inbox(), parse("kinety://app/inbox/"))
        assertEquals(DeepLink.Inbox(), parse("KINETY://app/inbox"))
        assertEquals(DeepLink.Issue("abc-123", "n-1"), parse("kinety://app/issue/abc-123?notificationId=n-1"))
        assertEquals(DeepLink.Inbox("n-2"), parse("kinety://app/inbox?notificationId=n-2"))
    }

    @Test
    fun appLinksNeedAnId() {
        assertNull(parse("kinety://app/issue"))
        assertNull(parse("kinety://app/issue/"))
        assertNull(parse("kinety://app"))
        assertNull(parse("kinety://app/unknown"))
    }

    @Test
    fun oauthCallbackIsNotADeepLink() {
        assertNull(parse("kinety://oauth-callback?__clerk_status=ok"))
    }

    @Test
    fun webLinks() {
        assertEquals(DeepLink.Project("KIN", "acme"), parse("https://kinety.app/acme/project/KIN"))
        assertEquals(DeepLink.Project("KIN", "acme"), parse("https://www.kinety.app/acme/projects/KIN?x=1"))
        assertEquals(DeepLink.Issue("i-1"), parse("https://kinety.app/acme/issues?issue=i-1"))
        assertEquals(DeepLink.Inbox(), parse("https://kinety.app/acme/inbox"))
        assertEquals(DeepLink.Carion, parse("https://kinety.app/acme/carion"))
    }

    @Test
    fun otherWebLinksAreIgnored() {
        assertNull(parse("https://kinety.app/"))
        assertNull(parse("https://kinety.app/privacy"))
        assertNull(parse("https://kinety.app/admin/inbox"))
        assertNull(parse("https://kinety.app/acme/issues"))
        assertNull(parse("https://evil.example/acme/inbox"))
        assertNull(parse("ftp://kinety.app/acme/inbox"))
        assertNull(parse("not a url"))
    }

    @Test
    fun percentEncodedIdsAreDecoded() {
        assertEquals(DeepLink.Issue("a b"), parse("kinety://app/issue/a%20b"))
    }
}
