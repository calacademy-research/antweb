package org.calacademy.antweb;

import java.util.Map;

/**
 * One meaning of "Images" everywhere on AntWeb (Brian Fisher, 2026-10-27: "We need to carry our definitions to every
 * place: consistency will keep us sane"):
 *
 *   Images       images of the ant (head, profile, dorsal and other views);
 *   Label images images of a specimen's labels, counted separately: "5 Images + label", "5 Images + 2 labels";
 *   Image files  every uploaded file, label images included (upload lists and reports, photographers' totals).
 *
 * docs/numbers.md section 1 ("Definitions"); the line under every list or table with an Images number is
 * web/common/imagesDefinition.jsp. Tested by ImagesAnywhereTest (junit, no database) and
 * tests/unit/test_image_counts_defined.py (which getters the pages may print).
 */
public final class ImageCounts {

    private ImageCounts() {
    }

    /** Shot type of a label image. */
    public static final String LABEL = "l";

    public static final String DEFINITION = "Images: images of the ant (head, profile, dorsal and other views);"
        + " label images are counted separately."
        // Brian Fisher, 2026-11-09: images of red-flagged specimens are not counted (StatisticsDb.NOT_RED_FLAGGED_IMAGE)
        + " Images of red-flagged specimens are not counted in the numbers of names and places.";
    public static final String FILES_DEFINITION = "Image files: every uploaded image file, label images included.";

    /**
     * The ONE rule in SQL (Brian Fisher, settled 20 Oct 2026, said again 23 Dec 2026): an image of the ant is any
     * image that is not a label (head h, profile p, dorsal d, ventral v, field f and any other view); a label image
     * has shot type l. An imaged specimen has at least one image of the ant. This is the condition the home page,
     * the place pages and the lists count by (StatisticsDb.ANT_IMAGE, alias i), given for any alias of the image
     * table: not a second copy. The search's views (the chooser of Compare images, View images, the Species list)
     * read it here. Test: ImagesAnywhereTest.
     */
    public static String antImageSql(String alias) {
        return org.calacademy.antweb.home.StatisticsDb.ANT_IMAGE.replace("i.shot_type", alias + ".shot_type");
    }

    /** A label image, alias of the image table given: the images antImageSql leaves out (as StatisticsDb.LABEL_IMAGES_SQL). */
    public static String labelImageSql(String alias) {
        return "not (" + antImageSql(alias) + ")";
    }

    /** A row of a list is imaged: a specimen with at least one image of the ant (a label image alone does not
     *  count); a row whose label images are not known, or that is no specimen, as it says itself (getHasImages). */
    public static boolean isImaged(Taxon t) {
        if (t == null) return false;
        if (t instanceof Specimen && ((Specimen) t).getAntImageCount() >= 0) return ((Specimen) t).getAntImageCount() > 0;
        return t.getHasImages();
    }

    public static boolean isLabel(String shot) {
        return shot != null && LABEL.equals(shot.trim().toLowerCase());
    }

    /**
     * A specimen's (or a set of images') numbers: "No Images", "Label only" (label images only), "1 Image",
     * "N Images", "N Images + label", "N Images + 2 labels" ("1 Image + label"). N in a span of class "numbers"
     * (the pages' tests read it).
     */
    public static String text(int antImages, int labelImages) {
        if (antImages <= 0 && labelImages <= 0) return "No Images";
        if (antImages <= 0) return "Label only" + (labelImages > 1 ? " (" + labelImages + " labels)" : "");
        return "<span class='numbers'>" + antImages + "</span> Image" + (antImages == 1 ? "" : "s") + labels(labelImages);
    }

    /** " + label", " + N labels" or "". */
    public static String labels(int labelImages) {
        if (labelImages <= 0) return "";
        return labelImages == 1 ? " + label" : " + " + labelImages + " labels";
    }

    /** "N image files" (files uploaded, labels included). */
    public static String filesText(int files) {
        return "<span class='numbers'>" + files + "</span> image file" + (files == 1 ? "" : "s");
    }

    /** {images of the ant, label images} of a specimen's images (Taxon.getImages()). */
    public static int[] of(Map<String, SpecimenImage> images) {
        int[] out = new int[2];
        if (images == null) return out;
        for (SpecimenImage i : images.values()) {
            if (i == null || i.getShot() == null || "null".equals(i.getShot()) || i.getNumber() <= 0) continue;
            if (isLabel(i.getShot())) out[1]++; else out[0]++;
        }
        return out;
    }

    /** text() of a specimen's images. */
    public static String text(Map<String, SpecimenImage> images) {
        int[] n = of(images);
        return text(n[0], n[1]);
    }
}
