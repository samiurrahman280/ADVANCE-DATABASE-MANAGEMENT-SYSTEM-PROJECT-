import java.sql.*;
public class TestConn {
  public static void main(String[] args) throws Exception {
    String[] urls = {"jdbc:oracle:thin:@127.0.0.1:1521:XE", "jdbc:oracle:thin:@localhost:1521:XE", "jdbc:oracle:thin:@//127.0.0.1:1521/XE", "jdbc:oracle:thin:@//localhost:1521/XE"};
    for (String u : urls) {
      try {
        Class.forName("oracle.jdbc.driver.OracleDriver");
        Connection c = DriverManager.getConnection(u, "scott", "tiger");
        System.out.println("OK " + u);
        c.close();
      } catch (Exception e) {
        System.out.println("FAIL " + u + " -> " + e.getMessage());
      }
    }
  }
}
