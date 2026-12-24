package test.org.calacademy.antweb;

import org.calacademy.antweb.TypeStatus;

/**
 * Not a JUnit test: prints the SQL that checks, in a real MySQL, that TypeStatus.groupSql gives every example value
 * of TypeStatusTest.EXAMPLES the same group as TypeStatus.groupOf (Java). Run it after changing a pattern:
 *   java -cp ... test.org.calacademy.antweb.TypeStatusSqlCheck | tools/localsite/run.sh --name x mysql -t
 * It must print examples = agree and no rows after it. TypeStatusDbTest does the same check on every pull request (MySQL
 * 8.4), so this is only for trying a pattern by hand. With one argument (a column,
 * for example s.type_status) it prints the group expression for that column, for a read-only report.
 */
public class TypeStatusSqlCheck {
  public static void main(String[] a) {
    if (a.length > 0) { System.out.println(TypeStatus.groupSql(a[0])); return; }
    StringBuilder sb = new StringBuilder("select v, want, " + TypeStatus.groupSql("v") + " got from (");
    boolean first = true;
    for (String[] e : TypeStatusTest.EXAMPLES) {
      sb.append(first ? "select " : " union all select ").append("'").append(e[0].replace("\\", "\\\\").replace("'", "''")).append("'").append(first ? " v, " : ", ").append("'").append(e[1]).append("'").append(first ? " want" : "");
      first = false;
    }
    sb.append(") x");
    System.out.println("select count(*) examples, sum(want = got) agree from (" + sb + ") y; select v, want, got from (" + sb + ") y where want != got;");
  }
}
