import java.io.File;
import org.apache.catalina.startup.Catalina;

/**
 * Starts Tomcat for the local test site (tools/localsite/run.sh) from the Tomcat jars that Ubuntu installs in
 * /usr/share/java. Reads conf/server.xml of catalina.base, like catalina.sh does in the AntWeb container.
 */
public class Launcher {
    public static void main(String[] args) throws Exception {
        String base = System.getProperty("catalina.base");
        if (base == null || !new File(base, "conf/server.xml").isFile()) {
            System.err.println("Launcher: set -Dcatalina.base to a folder with conf/server.xml");
            System.exit(2);
        }
        System.setProperty("catalina.home", base);
        Catalina catalina = new Catalina();
        catalina.setParentClassLoader(Launcher.class.getClassLoader());
        catalina.setAwait(true);
        catalina.load();
        catalina.start();
    }
}
