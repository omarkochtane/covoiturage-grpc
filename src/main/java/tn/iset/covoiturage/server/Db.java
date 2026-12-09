package tn.iset.covoiturage.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Acces MySQL (WAMP). Modifiable par variables d'environnement DB_URL, DB_USER, DB_PASS. */
public class Db {
    private static final String URL = env("DB_URL",
            "jdbc:mysql://localhost:3306/covoiturage?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8");
    private static final String USER = env("DB_USER", "root");
    private static final String PASS = env("DB_PASS", "");

    private static String env(String k, String def) {
        String v = System.getenv(k);
        return (v == null || v.isEmpty()) ? def : v;
    }

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}
