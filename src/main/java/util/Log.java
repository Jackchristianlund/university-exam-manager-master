package util;
/**
 * Minimal file-based logger.
 * Logs to app.log, audit.csv, login.log, and crud.log.
 * Each log entry includes a timestamp and relevant details.
 * Supports different log levels: INFO, WARN, ERROR, DEBUG.
 * Also provides audit logging with structured CSV output.
 * 
 * @author Kinga Dorota Dinter
 */
import auth.Session;
import model.Account;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Minimal file-based logger 
 */
public final class Log {
    private static final Path LOG_DIR = Paths.get("log");
    private static final Path LOG_FILE = LOG_DIR.resolve("app.log");
    private static final Path LOG_CSV = LOG_DIR.resolve("audit.csv");
    private static final Path LOG_LOGIN = LOG_DIR.resolve("login.log");
    private static final Path LOG_CRUD = LOG_DIR.resolve("crud.log");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static {
        try {
            if (!Files.exists(LOG_DIR)) Files.createDirectories(LOG_DIR);
            if (!Files.exists(LOG_FILE)) Files.createFile(LOG_FILE);
            if (!Files.exists(LOG_LOGIN)) Files.createFile(LOG_LOGIN);
            if (!Files.exists(LOG_CRUD)) Files.createFile(LOG_CRUD);
            if (!Files.exists(LOG_CSV)) {
                Files.createFile(LOG_CSV);
                // write header
                String header = "timestamp,username,category,action,details" + System.lineSeparator();
                Files.write(LOG_CSV, header.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
            }
        } catch (IOException e) {
            // If logging setup fails, print to stderr as a last resort
            System.err.println("Failed to initialize log file: " + e.getMessage());
        }
    }

    private Log() {}

    private static synchronized void writeLine(String line) {
        try {
            Files.write(LOG_FILE, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Failed to write log: " + e.getMessage());
        }
    }

    private static synchronized void writeCsv(LocalDateTime timestamp, String username, String category, String action, String details) {
        String ts = timestamp.format(TS);
        StringBuilder sb = new StringBuilder();
        sb.append(csvQuote(ts)).append(',')
          .append(csvQuote(username)).append(',')
          .append(csvQuote(category)).append(',')
          .append(csvQuote(action)).append(',')
          .append(csvQuote(details));
        try {
            Files.write(LOG_CSV, (sb.toString() + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Failed to write CSV log: " + e.getMessage());
        }
    }

    private static String csvQuote(String s) {
        if (s == null) return "";
        String v = s.replaceAll("[\r\n]+", " ");
        // escape double quotes by doubling them
        v = v.replace("\"", "\"\"");
        return '"' + v + '"';
    }

    private static String safe(String s) {
        if (s == null) return "";
        return s.replaceAll("[\r\n]+", " ").replaceAll("\\|", "_");
    }

    public static void audit(String username, String category, String action, String details) {
        LocalDateTime now = LocalDateTime.now();
        String line = String.format("%s | user=%s | %s | %s | %s", now.format(TS), safe(username), safe(category), safe(action), safe(details));
        writeLine(line);
        writeCsv(now, username, category, action, details);
        
        // Also write to category-specific log files
        writeToSpecificLog(category, line);
    }
    
    private static synchronized void writeToSpecificLog(String category, String line) {
        try {
            Path specificLog = null;
            if (category != null) {
                String cat = category.toUpperCase();
                if (cat.equals("LOGIN")) {
                    specificLog = LOG_LOGIN;
                } else if (cat.contains("STUDENT") || cat.contains("TEACHER") || cat.contains("COURSE") || cat.contains("ROOM")) {
                    specificLog = LOG_CRUD;
                }
            }
            
            if (specificLog != null) {
                Files.write(specificLog, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException e) {
            System.err.println("Failed to write specific log: " + e.getMessage());
        }
    }

    public static void info(String message) { audit("(system)", "INFO", "MESSAGE", message); }
    public static void warn(String message) { audit("(system)", "WARN", "MESSAGE", message); }
    public static void error(String message) { audit("(system)", "ERROR", "MESSAGE", message); }
    public static void debug(String message) { audit("(system)", "DEBUG", "MESSAGE", message); }

    /**
     * Builds a standardized actor label for audit logging.
     * The pattern is role:username, for example:
     * - admin:admin
     * - student:lqda0448
     * - teacher:daas0398
     *
     * When there is no active session or role, this method falls back
     * to the raw username without any prefix. This helper is static so
     * it can be reused from any service layer class.
     */
    public static String buildActorLabel(String username) {
        Account account = Session.getCurrentAccount();
        if (account == null || username == null || username.isBlank()) {
            return username != null ? username : "";
        }

        String role = account.role();
        if (role == null) {
            return username;
        }

        switch (role) {
            case "ADMIN":
                return "admin:" + username;
            case "STUDENT":
                return "student:" + username;
            case "TEACHER":
                return "teacher:" + username;
            default:
                return username;
        }
    }
}
