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

    private HttpSession session() {
        return (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {HttpSession.class}, (p, m, a) -> {
            if (m.getName().equals("getAttribute")) return ofSession.get(a[0]);
            if (m.getName().equals("removeAttribute")) { ofSession.remove(a[0]); return null; }
            throw new IllegalStateException(m.getName());
        });
    }

    private HttpServletRequest request(HttpSession session) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {HttpServletRequest.class}, (p, m, a) -> {
            if (m.getName().equals("getAttribute")) return ofRequest.get(a[0]);
            if (m.getName().equals("getSession")) { assertEquals("never opens a session", Boolean.FALSE, a[0]); return session; }
            throw new IllegalStateException(m.getName());
        });
    }

    private static Taxon withMap() {
        Taxon taxon = new Genus();
        taxon.setMap(new org.calacademy.antweb.Map());
        return taxon;
    }

    public void testTheTaxonStaysInTheVisitWithoutItsMap() {
        Taxon taxon = withMap();
        ofRequest.put("taxon", taxon);
        ofSession.put("taxon", taxon);
        ofSession.put("map", new org.calacademy.antweb.Map());
        ofSession.put("title", "Map of Diana");
        VisitMemory.release(request(session()));
        assertSame(taxon, ofSession.get("taxon"));
        assertNull(taxon.getMap());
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
}
