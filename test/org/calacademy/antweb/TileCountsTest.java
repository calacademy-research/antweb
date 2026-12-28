package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.ImagesAnywhere;

/**
 * The two numbers on a tile of the Images tab (Shot: Head; taxonChildImageSet.jsp) say what they count (visitor
 * reviews, 22 Dec 2026). "Camponotus cervicalis: 1 Specimen, 70 Images" on a place's page mixed the specimens of the
 * place with the images of all AntWeb, unlabelled: now "1 specimen here · 70 images in AntWeb". No database.
 */
public class TileCountsTest extends TestCase {

    private static final String DOT = " &middot; ";

    private static String n(String number) {
        return "<span class='numbers'>" + number + "</span>";
    }

    public void testAPlaceTileSaysWhatEachNumberCounts() {
        assertEquals("<span id=\"next_in_taxon\">" + n("1") + " specimen here</span>" + DOT + "<span class=\"tile_images\">" + n("70") + " images in AntWeb</span>",
            ImagesAnywhere.tileCounts("Specimen", 1, 70, "here"));
        assertEquals("<span id=\"next_in_taxon\">" + n("12") + " specimens here</span>" + DOT + "<span class=\"tile_images\">" + n("1") + " image in AntWeb</span>",
            ImagesAnywhere.tileCounts("Specimens", 12, 1, "here"));
        // a genus tile: its species in the place; thousands separators
        assertEquals("<span id=\"next_in_taxon\">" + n("123") + " species here</span>" + DOT + "<span class=\"tile_images\">" + n("8,754") + " images in AntWeb</span>",
            ImagesAnywhere.tileCounts("Species", 123, 8754, "here"));
        assertEquals("<span id=\"next_in_taxon\">" + n("1,234") + " specimens in CASC</span>" + DOT + "<span class=\"tile_images\">" + n("70") + " images in AntWeb</span>",
            ImagesAnywhere.tileCounts("Specimens", 1234, 70, "in CASC"));
    }

    public void testAllOfAntWebNeedsNoScopeWords() {
        // both numbers are of all AntWeb: nothing to tell apart
        assertEquals("<span id=\"next_in_taxon\">" + n("1") + " specimen</span>" + DOT + "<span class=\"tile_images\">" + n("70") + " images</span>",
            ImagesAnywhere.tileCounts("Specimen", 1, 70, null));
    }

    public void testNoneAndUnknown() {
        assertEquals("<span id=\"next_in_taxon\">no specimens here</span>" + DOT + "<span class=\"tile_images\">no images in AntWeb</span>",
            ImagesAnywhere.tileCounts("Specimens", 0, 0, "here"));
        // a count that is not known (TaxonSet: -1) or has no name: the images alone, and the page's script still finds the span
        assertEquals("<span id=\"next_in_taxon\"></span><span class=\"tile_images\">" + n("70") + " images in AntWeb</span>",
            ImagesAnywhere.tileCounts("Specimens", -1, 70, "here"));
        assertEquals("<span id=\"next_in_taxon\"></span><span class=\"tile_images\">" + n("70") + " images</span>",
            ImagesAnywhere.tileCounts(null, 5, 70, null));
    }

    /** A name on the page that is not on the place's list counts the specimens collected there (Tapinoma mg04, Comoros). */
    public void testANameThatIsNotOnTheList() {
        assertEquals("14 specimens here · 29 images in AntWeb", ImagesAnywhere.addedTile(14, 29, "here", false));
        assertEquals("1 specimen here · 3 images in AntWeb", ImagesAnywhere.addedTile(1, 3, "here", false));
        // not known: left out, never "no specimens here"
        assertEquals("3 images in AntWeb", ImagesAnywhere.addedTile(-1, 3, "here", false));
        assertEquals("3 images in AntWeb", ImagesAnywhere.addedTile(0, 3, "here", false));
    }

    public void testThePlainTextForTheTooltip() {
        assertEquals("1 specimen here · 70 images in AntWeb", ImagesAnywhere.tileCountsText("Specimen", 1, 70, "here"));
        assertEquals("70 images in AntWeb", ImagesAnywhere.tileCountsText("Specimens", -1, 70, "here"));
    }

    public void testTheScopeOfAPage() {
        assertEquals("here", ImagesAnywhere.tileScope(new org.calacademy.antweb.geolocale.Country()));
        assertEquals("here", ImagesAnywhere.tileScope(new org.calacademy.antweb.geolocale.Bioregion()));
        org.calacademy.antweb.Project all = new org.calacademy.antweb.Project();
        all.setName("allantwebants");
        assertNull(ImagesAnywhere.tileScope(all));
        assertNull(ImagesAnywhere.tileScope(null));
        org.calacademy.antweb.Project list = new org.calacademy.antweb.Project();
        list.setName("madagascarants");
        assertEquals("in this list", ImagesAnywhere.tileScope(list));
        org.calacademy.antweb.Museum museum = new org.calacademy.antweb.Museum();
        museum.setCode("CASC");
        assertEquals("in CASC", ImagesAnywhere.tileScope(museum));
    }
}
