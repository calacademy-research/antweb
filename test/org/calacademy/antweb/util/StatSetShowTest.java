package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.StatSet;

/**
 * The Bioregion Data and Museum Data tables of statsPage.do (2026-12-09): counts were shown without a thousands
 * separator (14532) while every other number of the page has one (14,532). getValue still gives the plain number.
 */
public class StatSetShowTest extends TestCase {

    public void testCountsHaveAThousandsSeparator() {
        StatSet s = new StatSet("Neotropical");
        s.set1("Subfamilies", 14);
        s.set2("Genera", 153);
        s.set3("Species", 14532);
        s.set4("Subspecies", 1000);
        String row = s.toString();
        assertTrue(row, row.contains("<td>14</td><td>153</td><td>14,532</td><td>1,000</td>"));
        assertEquals(14532, s.getValue(3));
    }
}
