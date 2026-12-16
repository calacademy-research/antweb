package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.SciName;

/**
 * Scientific names of genus rank and below are written in italics in page titles (design rule 8, 2026-12-09);
 * names above genus (subfamily, tribe, family) are not. A specimen identified only to subfamily carries a
 * placeholder genus in brackets, "(formicinae)": no italics.
 */
public class SciNameTest extends TestCase {

    public void testGenusAndBelowAreItalic() {
        assertEquals("<i>Camponotus</i>", SciName.html("genus", "Camponotus"));
        assertEquals("<i>Camponotus (Myrmosericus)</i>", SciName.html("subgenus", "Camponotus (Myrmosericus)"));
        assertEquals("<i>Nesomyrmex clavipilis</i>", SciName.html("species", "Nesomyrmex clavipilis"));
        assertEquals("<i>Crematogaster aberrans assmuthi</i>", SciName.html("subspecies", "Crematogaster aberrans assmuthi"));
    }

    public void testAboveGenusIsNotItalic() {
        assertEquals("Formicinae", SciName.html("subfamily", "Formicinae"));
        assertEquals("Camponotini", SciName.html("tribe", "Camponotini"));
        assertEquals("Formicidae", SciName.html("family", "Formicidae"));
        assertEquals("CASENT0103190", SciName.html("specimen", "CASENT0103190"));
        assertEquals("Formicinae", SciName.html(null, "Formicinae"));
    }

    public void testBlankNameStaysBlank() {
        assertEquals("", SciName.html("species", null));
        assertEquals("", SciName.html("species", ""));
        assertEquals(" ", SciName.html("species", " "));
    }

    public void testSpecimenNameIsItalicWhenIdentifiedToGenus() {
        assertEquals("<i>Mystrium mysticum</i>", SciName.specimenHtml("mystrium", "Mystrium mysticum"));
        assertEquals("<i>Camponotus</i>", SciName.specimenHtml("camponotus", "Camponotus"));
        assertEquals("Formicinae", SciName.specimenHtml(null, "Formicinae"));
        // review of 020ad41: a genus of "indet" or "undet" is not an identification to genus (PlaceTotals rule)
        assertEquals("indet sp.", SciName.specimenHtml("indet", "indet sp."));
        assertEquals("undet", SciName.specimenHtml("Undet", "undet"));
        assertEquals("Formicinae", SciName.specimenHtml("", "Formicinae"));
        assertEquals("(formicinae)", SciName.specimenHtml("(formicinae)", "(formicinae)"));
    }

    /** Brian 2026-12-10: the endemic and introduced lists give author and year after each name, outside the link. */
    public void testAuthorFollowsTheNameUpright() {
        assertEquals(" <span class=\"sci_author\">Forel, 1895</span>", SciName.authorHtml("Forel, 1895"));
        assertEquals(" <span class=\"sci_author\">(Smith, 1858)</span>", SciName.authorHtml(" (Smith, 1858) "));
        assertEquals(" <span class=\"sci_author\">Yoshimura &amp; Fisher, 2014</span>", SciName.authorHtml("Yoshimura & Fisher, 2014"));
        assertEquals(" <span class=\"sci_author\">Yoshimura &amp; Fisher, 2014</span>", SciName.authorHtml("Yoshimura &amp; Fisher, 2014"));
    }

    public void testNoAuthorGivesNothingAndMarkupIsEscaped() {
        assertEquals("", SciName.authorHtml(null));
        assertEquals("", SciName.authorHtml("  "));
        assertEquals(" <span class=\"sci_author\">&lt;b&gt;x</span>", SciName.authorHtml("<b>x"));
        // the database holds "et al." with its italics; they stay markup (seen on staging 2026-12-10)
        assertEquals(" <span class=\"sci_author\">Hita Garcia <i>et al.</i>, 2010</span>", SciName.authorHtml("Hita Garcia <i>et al.</i>, 2010"));
    }

    /** Brian Fisher 2026-12-16: "(indet) and morphospecies codes are not valid names and should not be italiced
     *  anywhere you list genus and species names". The genus stays in italics; the part that is not a name is upright. */
    public void testIndetAndMorphospeciesCodesAreUpright() {
        assertEquals("<i>Pheidole</i> (indet)", SciName.html("species", "Pheidole (indet)"));
        assertEquals("<i>Pheidole</i> mg048", SciName.html("species", "Pheidole mg048"));
        assertEquals("<i>Crematogaster</i> jtl-022", SciName.html("species", "Crematogaster jtl-022"));
        assertEquals("<i>Pheidole</i> sikorae_group", SciName.html("species", "Pheidole sikorae_group"));
        assertEquals("<i>Tetramorium</i> a", SciName.html("species", "Tetramorium a"));
        assertEquals("<i>Camponotus</i> sp. 3", SciName.html("species", "Camponotus sp. 3"));
        assertEquals("<i>Pheidole</i> cf. <i>megacephala</i>", SciName.html("species", "Pheidole cf. megacephala"));
        assertEquals("<i>Camponotus</i> indet", SciName.html("genus", "Camponotus indet"));
        // a subgenus in brackets is a name; a subspecies after a code keeps its italics
        assertEquals("<i>Camponotus (Myrmosericus) rufoglaucus</i>", SciName.html("species", "Camponotus (Myrmosericus) rufoglaucus"));
        assertEquals("<i>Pheidole</i> (indet)", SciName.specimenHtml("pheidole", "Pheidole (indet)"));
        assertEquals("<i>Pheidole</i> mg048", SciName.name("Pheidole mg048"));
        assertEquals("<i>Mystrium rogeri</i>", SciName.name("Mystrium rogeri"));
        assertEquals("", SciName.name(null));
    }
}
