package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.Project;

/**
 * The default view (2026-12-09): its database row says "All Antweb"; pages show "All AntWeb", the way the site's
 * name is written everywhere. Other projects, and a default view that has been given another title, are shown as stored.
 */
public class ProjectTitleTest extends TestCase {

    public void testDefaultViewIsWrittenAllAntWeb() {
        Project p = new Project(Project.ALLANTWEBANTS);
        p.setTitle("All Antweb");
        assertEquals("All AntWeb", p.getTitle());
    }

    public void testOtherTitlesAreShownAsStored() {
        Project p = new Project(Project.ALLANTWEBANTS);
        p.setTitle("All AntWeb Ants");
        assertEquals("All AntWeb Ants", p.getTitle());
        Project q = new Project("fossilants");
        q.setTitle("All Antweb");
        assertEquals("All Antweb", q.getTitle());
    }
}
