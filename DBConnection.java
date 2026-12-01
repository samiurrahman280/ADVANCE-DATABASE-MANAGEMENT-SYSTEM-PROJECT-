//******************American International University-Bangladesh (AIUB) */
//******************Advanced Databse Management System (ADMS) Project - Innovation Management System (IMS) */
//******************** Developed by Arfan Rahman Tonmoy (23-51598-2) (arfanrahman12@gmail.com) */
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class DBConnection {

    private static final String[] URL_CANDIDATES = {
            "jdbc:oracle:thin:@127.0.0.1:1521:XE",
            "jdbc:oracle:thin:@localhost:1521:XE",
            "jdbc:oracle:thin:@//127.0.0.1:1521/XE",
            "jdbc:oracle:thin:@//localhost:1521/XE",
            "jdbc:oracle:thin:@127.0.0.1:1521:ORCL",
            "jdbc:oracle:thin:@localhost:1521:ORCL",
            "jdbc:oracle:thin:@//127.0.0.1:1521/ORCL",
            "jdbc:oracle:thin:@//localhost:1521/ORCL"
    };

    private static final String DEFAULT_USER = "scott";
    private static final String DEFAULT_PASSWORD = "tiger";
    private static final int DEFAULT_ADMIN_ID = 100001;
    private static final String DEFAULT_ADMIN_NAME = "adminPass";

    public static Connection getConnection() throws SQLException {
        String user = System.getProperty("oracle.user", DEFAULT_USER);
        String password = System.getProperty("oracle.password", DEFAULT_PASSWORD);

        List<String> driverCandidates = new ArrayList<>();
        driverCandidates.add("oracle.jdbc.driver.OracleDriver");
        driverCandidates.add("oracle.jdbc.OracleDriver");

        SQLException lastException = null;
        for (String driverClass : driverCandidates) {
            try {
                Class.forName(driverClass);
                break;
            } catch (ClassNotFoundException ignored) {
                // Try the next driver candidate.
            }
        }

        boolean driverLoaded = false;
        for (String driverClass : driverCandidates) {
            try {
                Class.forName(driverClass);
                driverLoaded = true;
                break;
            } catch (ClassNotFoundException ignored) {
                // Try the next driver candidate.
            }
        }

        if (!driverLoaded) {
            throw new SQLException("Oracle JDBC driver not found. Add the Oracle JDBC jar to the classpath.");
        }

        for (String url : URL_CANDIDATES) {
            try {
                Connection connection = DriverManager.getConnection(url, user, password);
                ensureRequiredSchema(connection);
                ensureAdminUser(connection);
                ensureSequences(connection);
                return connection;
            } catch (SQLException e) {
                lastException = e;
            }
        }

        throw lastException != null
                ? lastException
                : new SQLException("Unable to connect to the Oracle database. Verify that Oracle XE is running and listening on port 1521.");
    }

    private static void ensureRequiredSchema(Connection connection) throws SQLException {
        ensureTable(connection, "DEPARTMENT",
                "CREATE TABLE DEPARTMENT (DeptID NUMBER(6) PRIMARY KEY, DeptName VARCHAR2(100) NOT NULL, Description VARCHAR2(200))");
        ensureTable(connection, "USER_ACCOUNT",
                "CREATE TABLE USER_ACCOUNT (UserID NUMBER(6) PRIMARY KEY, Username VARCHAR2(50) NOT NULL UNIQUE, PasswordHash VARCHAR2(64) NOT NULL, Role VARCHAR2(30), Email VARCHAR2(100), Status VARCHAR2(20) NOT NULL)");
        ensureTable(connection, "INNOVATOR",
                "CREATE TABLE INNOVATOR (InnovatorID NUMBER(6) PRIMARY KEY, UserID NUMBER(6) NOT NULL UNIQUE, DeptID NUMBER(6), Name VARCHAR2(100), Email VARCHAR2(100), Phone VARCHAR2(25), Expertise VARCHAR2(200), CONSTRAINT fk_innovator_user FOREIGN KEY (UserID) REFERENCES USER_ACCOUNT(UserID), CONSTRAINT fk_innovator_dept FOREIGN KEY (DeptID) REFERENCES DEPARTMENT(DeptID))");

        ensureSequence(connection, "USER_SEQ", "USER_ACCOUNT", "UserID");
        ensureSequence(connection, "INNOVATOR_SEQ", "INNOVATOR", "InnovatorID");
        ensureDefaultDepartment(connection);
    }

    private static void ensureTable(Connection connection, String tableName, String createSql) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        try (ResultSet rs = metaData.getTables(null, null, tableName, new String[]{"TABLE"})) {
            if (!rs.next()) {
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute(createSql);
                }
            }
        } catch (SQLException e) {
            if (e.getErrorCode() != 955) {
                throw e;
            }
        }
    }

    private static void ensureSequence(Connection connection, String sequenceName, String tableName, String idColumn) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM user_sequences WHERE sequence_name = ?")) {
            ps.setString(1, sequenceName.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        } catch (SQLException e) {
            if (e.getErrorCode() != 942) {
                // ignore and continue with create attempt
            }
        }

        long startWith = 1;
        try (PreparedStatement pmax = connection.prepareStatement("SELECT NVL(MAX(" + idColumn + "),0)+1 FROM " + tableName)) {
            try (ResultSet rmax = pmax.executeQuery()) {
                if (rmax.next()) startWith = rmax.getLong(1);
            }
        } catch (SQLException e) {
            startWith = 1;
        }

        String createSql = "CREATE SEQUENCE " + sequenceName + " START WITH " + startWith + " INCREMENT BY 1 NOCACHE NOCYCLE";
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createSql);
        } catch (SQLException e) {
            if (e.getErrorCode() != 955 && e.getErrorCode() != 2289) {
                throw e;
            }
        }
    }

    private static void ensureDefaultDepartment(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM DEPARTMENT WHERE DeptID = 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }

        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO DEPARTMENT (DeptID, DeptName, Description) VALUES (1, ?, ?)")) {
            ps.setString(1, "Default Department");
            ps.setString(2, "Auto-created department for registrations");
            ps.executeUpdate();
        } catch (SQLException e) {
            if (e.getErrorCode() != 1 && e.getErrorCode() != 2291) {
                throw e;
            }
        }
    }

    private static void ensureSequences(Connection connection) {
        String[] seqNames = {"USER_SEQ", "INNOVATOR_SEQ"};
        for (String seq : seqNames) {
            try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM user_sequences WHERE sequence_name = ?")) {
                ps.setString(1, seq);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) == 0) {
                        // sequence missing - attempt to create with start value = NVL(MAX(id),0)+1
                        String idColumn = seq.equals("USER_SEQ") ? "UserID" : "InnovatorID";
                        String tableName = seq.equals("USER_SEQ") ? "USER_ACCOUNT" : "INNOVATOR";
                        long startWith = 1;
                        try (PreparedStatement pmax = connection.prepareStatement("SELECT NVL(MAX(" + idColumn + "),0)+1 FROM " + tableName)) {
                            try (ResultSet rmax = pmax.executeQuery()) {
                                if (rmax.next()) startWith = rmax.getLong(1);
                            }
                        } catch (SQLException e) {
                            // table may not exist yet; default startWith = 1
                            startWith = 1;
                        }

                        String createSql = "CREATE SEQUENCE " + seq + " START WITH " + startWith + " INCREMENT BY 1 NOCACHE NOCYCLE";
                        try (Statement stmt = connection.createStatement()) {
                            stmt.execute(createSql);
                        }
                    }
                }
            } catch (SQLException e) {
                // ignore - user may not have privileges to query or create sequences
            }
        }
    }

    public static int parseAdminId(String input) {
        if (input == null) {
            return 0;
        }

        String value = input.trim();
        if (value.isEmpty()) {
            return 0;
        }

        if (value.equalsIgnoreCase("adminID") || value.equalsIgnoreCase("adminid")) {
            return DEFAULT_ADMIN_ID;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void ensureAdminUser(Connection connection) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        try (ResultSet rs = metaData.getTables(null, null, "ADMIN_USER", new String[]{"TABLE"})) {
            if (!rs.next()) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE ADMIN_USER (AdminID NUMBER(6) NOT NULL, UserID NUMBER(6) NOT NULL, Name VARCHAR2(60) NOT NULL, Email VARCHAR2(80), Phone VARCHAR2(20), CONSTRAINT pk_admin PRIMARY KEY (AdminID))");
                }
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE ADMIN_USER ADD CONSTRAINT fk_admin_user FOREIGN KEY (UserID) REFERENCES USER_ACCOUNT(UserID)");
        } catch (SQLException e) {
            if (e.getErrorCode() != 942 && e.getErrorCode() != 2275 && e.getErrorCode() != 2264) {
                throw e;
            }
        }

        try (PreparedStatement checkStatement = connection.prepareStatement(
                "SELECT COUNT(*) FROM ADMIN_USER WHERE AdminID = ?")) {
            checkStatement.setInt(1, DEFAULT_ADMIN_ID);
            try (ResultSet rs = checkStatement.executeQuery()) {
                if (rs.next() && rs.getInt(1) == 0) {
                    try (PreparedStatement insertStatement = connection.prepareStatement(
                            "INSERT INTO ADMIN_USER (AdminID, UserID, Name, Email, Phone) VALUES (?, ?, ?, ?, ?)")) {
                        insertStatement.setInt(1, DEFAULT_ADMIN_ID);
                        insertStatement.setInt(2, 1);
                        insertStatement.setString(3, DEFAULT_ADMIN_NAME);
                        insertStatement.setNull(4, java.sql.Types.VARCHAR);
                        insertStatement.setNull(5, java.sql.Types.VARCHAR);
                        insertStatement.executeUpdate();
                    } catch (SQLException e) {
                        if (e.getErrorCode() != 2291) {
                            throw e;
                        }
                    }
                }
            }
        }
    }
}
