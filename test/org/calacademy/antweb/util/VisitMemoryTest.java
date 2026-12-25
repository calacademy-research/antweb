package test.org.calacademy.antweb.util;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import junit.framework.TestCase;

import org.calacademy.antweb.Genus;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.util.VisitMemory;

/** The map of a page is not kept in the visit when the page has been sent (25 Dec 2026: 4,330 maps filled the memory). */
public class VisitMemoryTest extends TestCase {

    private final Map<String, Object> ofRequest = new HashMap<>(), ofSession = new HashMap<>();

    private final java.util.List<String> unexpected = new java.util.ArrayList<>();   // release() never throws: noted here
    private boolean isNew = false;
    private int life = 30 * 60;

    private Object noted(java.lang.reflect.Method m) {
        unexpected.add(m.getName());
        throw new IllegalStateException(m.getName());
    }

    @Override protected void tearDown() {
        assertTrue("release() met: " + unexpected, unexpected.isEmpty());
    }

    private jakarta.servlet.ServletContext context() {
        return (jakarta.servlet.ServletContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {jakarta.servlet.ServletContext.class},
            (p, m, a) -> m.getName().equals("getSessionTimeout") ? (Object) 30 : noted(m));
    }

    private HttpSession session() {
        return (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {HttpSession.class}, (p, m, a) -> {
            if (m.getName().equals("getAttribute")) return ofSession.get(a[0]);
            if (m.getName().equals("removeAttribute")) { ofSession.remove(a[0]); return null; }
            if (m.getName().equals("isNew")) return isNew;
            if (m.getName().equals("getServletContext")) return context();
            if (m.getName().equals("getMaxInactiveInterval")) return life;
            if (m.getName().equals("setMaxInactiveInterval")) { life = (Integer) a[0]; return null; }
            return noted(m);
        });
    }

    private HttpServletRequest request(HttpSession session) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {HttpServletRequest.class}, (p, m, a) -> {
            if (m.getName().equals("getAttribute")) return ofRequest.get(a[0]);
            if (m.getName().equals("getSession")) { assertEquals("never opens a session", Boolean.FALSE, a[0]); return session; }
            return noted(m);
        });
    }

    private static Taxon withMap() {
        Taxon taxon = new Genus();
        taxon.setMap(new org.calacademy.antweb.Map());
        return taxon;
    }

    public void testTheTaxonStaysInTheVisitWithoutItsMap() {
        Taxon taxon = withMap(), child = withMap();
        taxon.setChildren(new java.util.ArrayList<>(java.util.List.of(child)));   // map comparison
        ofRequest.put("taxon", taxon);
        ofSession.put("taxon", taxon);
        ofSession.put("map", new org.calacademy.antweb.Map());
        ofSession.put("title", "Map of Diana");
        VisitMemory.release(request(session()));
        assertSame(taxon, ofSession.get("taxon"));
        assertNull(taxon.getMap());
        assertNull(child.getMap());
        assertFalse(ofSession.containsKey("map"));
        assertEquals("Map of Diana", ofSession.get("title"));
    }

    /** Two pages of one visit at the same time: the other page's taxon, still being drawn, keeps its map. */
    public void testTheTaxonOfAnotherPageIsLeftAlone() {
        Taxon other = withMap();
        ofRequest.put("taxon", withMap());
        ofSession.put("taxon", other);
        VisitMemory.release(request(session()));
        assertNotNull(other.getMap());
    }

    public void testAPageWithoutTaxonOrVisit() {
        VisitMemory.release(request(null));
        ofRequest.put("taxon", "not a taxon");
        VisitMemory.release(request(session()));
    }

    /** A visit of one page (every page of a robot) is kept for 5 minutes, from the second page on 30 as before. */
    public void testAVisitOfOnePageIsKeptShorter() {
        isNew = true;
        VisitMemory.release(request(session()));
        assertEquals(VisitMemory.ONE_PAGE_SECONDS, life);
        isNew = false;
        VisitMemory.release(request(session()));
        assertEquals(30 * 60, life);
        VisitMemory.release(request(session()));
        assertEquals(30 * 60, life);
    }

    /** Search results and collections (Compare, Map) and a logged-in visit keep the full time from the first page. */
    public void testSearchResultsAndLoginsKeepTheFullTime() {
        for (String name : new String[] {"activeSession", "accessLogin"}) {
            ofSession.clear();
            ofSession.put(name, "x");
            isNew = true;
            VisitMemory.release(request(session()));
            assertEquals(name, 30 * 60, life);
        }
    }
}
