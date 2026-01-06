package service;

import auth.Passwords;
import auth.Session;
import dao.AccountDao;
import util.Log;
import dao.StudentDao;
import dao.impl.AccountDaoJdbc;
import dao.impl.StudentDaoJdbc;
import model.Account;
import model.Student;

import dao.TeacherDao;
import dao.impl.TeacherDaoJdbc;
import model.Teacher;

import java.security.SecureRandom;
import java.util.List;
import java.util.Objects;

/**
 * AdminService – business layer for admin features using the current StudentDao API.
 *
 * Matches the provided DAO exactly:
 * - countAll / countByQuery
 * - findPage(limit, offset, orderBy, asc) / findPageByQuery(query, limit, offset, orderBy, asc)
 * - insert(Student) -> generated id (or -1)
 * - update(Student) -> true if DB reports 1 row changed (MySQL returns 0 on no-op)
 * - deleteById(int)
 *
 * Key behavior:
 * - Validates/normalizes inputs.
 * - Whitelists orderBy to avoid bad column names.
 * - Treats "no-op" updates as success (returns true even if DAO.update(...) returned false),
 *   because with MySQL identical values often yield 0 affected rows. This matches the UI’s
 *   expectation that pressing Save without changes should not show a failure.
 *6
 * Beginner-friendly: no SQL here; all persistence is delegated to the DAO.
 *
 * @author Sondre Hall Jenssen
 */
public class AdminService {

    private final StudentDao studentDao;
    private final AccountDao accountDao;
    //teacher
    private final TeacherDao teacherDao;
    private final AuthorizationService authorizationService = new AuthorizationService();


    /** Default constructor uses JDBC implementations. */
    public AdminService() {
        this(new StudentDaoJdbc(), new AccountDaoJdbc(), new TeacherDaoJdbc());
        //teacher
    }

    /** DI-friendly constructor. */
    public AdminService(StudentDao studentDao, AccountDao accountDao, TeacherDao teacherDao) {
        this.studentDao = Objects.requireNonNull(studentDao, "studentDao");
        this.accountDao = Objects.requireNonNull(accountDao, "accountDao");
        this.teacherDao = Objects.requireNonNull(teacherDao, "teacherDao");
    }

    //Teacher
   
    // ---------------------------------------------------------------------
    // Students – READ
    // ---------------------------------------------------------------------

    public int countStudents(String query) throws Exception {
        authorizationService.requireAdmin();
        String q = normalizeQuery(query);
        if (q.isEmpty()) {
            return studentDao.countAll();
        } else {
            return studentDao.countByQuery(q);
        }
    }

    //teacher
     public int countTeacher(String query) throws Exception {
          authorizationService.requireAdmin();
        String q = normalizeQuery(query);
        if (q.isEmpty()) {
            return teacherDao.countAll();
        } else {
            return teacherDao.countByQuery(q);
        }
    }
    /**
     * Returns a 1-based page of students, optionally filtered by query.
     * Uses DAO signatures: findPage(limit, offset, orderBy, asc) and
     * findPageByQuery(query, limit, offset, orderBy, asc).
     */
    public List<Student> getStudentsPage(int page,
                                         int pageSize,
                                         String query,
                                         String orderBy,
                                         boolean ascending) throws Exception {
        authorizationService.requireAdmin();
        int safePage     = Math.max(1, page);
        int safePageSize = Math.max(1, pageSize);
        int offset       = (safePage - 1) * safePageSize;

        String q  = normalizeQuery(query);
        String ob = sanitizeOrderBy(orderBy);
        boolean asc = ascending;

        if (q.isEmpty()) {
            return studentDao.findPage(safePageSize, offset, ob, asc);
        } else {
            return studentDao.findPageByQuery(q, safePageSize, offset, ob, asc);
        }
    }

    // ---------------------------------------------------------------------
    // Students – CREATE
    // ---------------------------------------------------------------------

    //teacher
     /**
     * Returns a 1-based page of students, optionally filtered by query.
     * Uses DAO signatures: findPage(limit, offset, orderBy, asc) and
     * findPageByQuery(query, limit, offset, orderBy, asc).
     */
    public List<Teacher> getTeacherPage(int page,
                                         int pageSize,
                                         String query,
                                         String orderBy,
                                         boolean ascending) throws Exception {
        authorizationService.requireAdmin();
        int safePage     = Math.max(1, page);
        int safePageSize = Math.max(1, pageSize);
        int offset       = (safePage - 1) * safePageSize;

        String q  = normalizeQuery(query);
        String ob = sanitizeOrderBy(orderBy);
        boolean asc = ascending;

        if (q.isEmpty()) {
            return teacherDao.findPage(safePageSize, offset, ob, asc);
        } else {
            return teacherDao.findPageByQuery(q, safePageSize, offset, ob, asc);
        }
    }

    /**
     * Creates a student row. Returns the created Student with generated id, or null on failure.
     * (No email uniqueness check here because the current DAO does not expose one.)
     */
    public Student createStudent(String firstName, String lastName, String email) throws Exception {
        authorizationService.requireAdmin();
        String fn = normalizeName(firstName);
        String ln = normalizeName(lastName);
        String em = normalizeEmail(email);

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return null;
        }

        Student toInsert = new Student(0, 0, fn, ln, em);
        int newId = studentDao.insert(toInsert);
        if (newId > 0) {
            Log.audit("(system)", "STUDENT", "CREATE", "Created student: " + fn + " " + ln + " (ID: " + newId + ")");
            return new Student(newId, 0, fn, ln, em);
        }
        return null;
    }


    //teacher
    public Teacher createTeacher(String firstName, String lastName, String department, String email) throws Exception {
        authorizationService.requireAdmin();
        String fn = normalizeName(firstName);
        String ln = normalizeName(lastName);
        String em = normalizeEmail(email);

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return null;
        }

        String dept = department == null ? "" : department.trim();

        Teacher toInsert = new Teacher(0, 0, fn, ln, dept, em);
        int newId = teacherDao.insert(toInsert);
        if (newId > 0) {
            Log.audit("(system)", "TEACHER", "CREATE", "Created teacher: " + fn + " " + ln + " (ID: " + newId + ")");
            return new Teacher(newId, 0, fn, ln, dept, em);
        }
        return null;
    }
    /**
     * Creates a student together with a login account.
     * Returns a simple DTO containing the created Student and the
     * generated credentials for display in the UI.
     */
    public CreatedStudentAccount createStudentWithAccount(String firstName,
                                                          String lastName,
                                                          String email) throws Exception {
        authorizationService.requireAdmin();
        String fn = normalizeName(firstName);
        String ln = normalizeName(lastName);
        String em = normalizeEmail(email);

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return null;
        }

        // 1) Create the account first so we have a valid foreign key.
        String username = generateUniqueUsername(fn, ln);
        String plainPassword = generateRandomPassword(8);

        char[] passChars = plainPassword.toCharArray();
        byte[] salt = Passwords.newSalt();
        byte[] hash;
        try {
            hash = Passwords.hash(passChars, salt, Passwords.DEFAULT_ITERATIONS);
        } finally {
            java.util.Arrays.fill(passChars, '\0');
        }

        Account toInsert = new Account(
                0,
                username,
                "STUDENT",
            null,
                hash,
                salt,
                Passwords.DEFAULT_ITERATIONS,
                Passwords.ALGO
        );

        Account createdAccount = accountDao.insert(toInsert);
        if (createdAccount == null || createdAccount.id() <= 0) {
            // Account creation failed - do not insert student, signal failure.
            return null;
        }

        // 2) Insert the student row using the newly created account id.
        Student studentToInsert = new Student(0, createdAccount.id(), fn, ln, em);
        int newStudentId = studentDao.insert(studentToInsert);
        if (newStudentId <= 0) {
            // Student insert failed - for this simple project we keep the account,
            // but signal failure to the UI.
            return null;
        }

        Student createdStudent = new Student(newStudentId, createdAccount.id(), fn, ln, em);
        String adminUser = resolveAdminUsername();
        Log.audit(adminUser, "STUDENT", "CREATE_WITH_ACCOUNT", "Admin " + adminUser + " created student with account: " + username + " (Student ID: " + newStudentId + ")");

        // Return the linked student and generated credentials to the caller.
        return new CreatedStudentAccount(createdStudent, username, plainPassword);
    }

     /**
     * Creates a teacher together with a login account.
     * Returns a simple DTO containing the created Teacher and the
     * generated credentials for display in the UI.
     */
    public CreatedTeacherAccount createTeacherWithAccount(String firstName,
                                                          String lastName,
                                                          String department,
                                                          String email) throws Exception {
        authorizationService.requireAdmin();
        String fn = normalizeName(firstName);
        String ln = normalizeName(lastName);
        String em = normalizeEmail(email);

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return null;
        }

        // 1) Create the account first so we have a valid foreign key.
        String username = generateUniqueUsername(fn, ln);
        String plainPassword = generateRandomPassword(8);

        char[] passChars = plainPassword.toCharArray();
        byte[] salt = Passwords.newSalt();
        byte[] hash;
        try {
            hash = Passwords.hash(passChars, salt, Passwords.DEFAULT_ITERATIONS);
        } finally {
            java.util.Arrays.fill(passChars, '\0');
        }

        Account toInsert = new Account(
                0,
                username,
                "TEACHER",
            null,
                hash,
                salt,
                Passwords.DEFAULT_ITERATIONS,
                Passwords.ALGO
        );

        Account createdAccount = accountDao.insert(toInsert);
        if (createdAccount == null || createdAccount.id() <= 0) {
            // Account creation failed - do not insert teacher, signal failure.
            throw new Exception("Account creation failed when creating teacher (account insert returned null or invalid id)");
        }

        // 2) Insert the teacher row using the newly created account id.
        String dept = department == null ? "" : department.trim();
        Teacher teacherToInsert = new Teacher(0, createdAccount.id(), fn, ln, dept, em);
        int newTeacherId = teacherDao.insert(teacherToInsert);
        if (newTeacherId <= 0) {
            // Teacher insert failed - for this simple project we keep the account,
            // but signal failure to the UI.
            throw new Exception("Teacher insert failed (teacherDao.insert returned non-positive id)");
        }

        Teacher createdTeacher = new Teacher(newTeacherId, createdAccount.id(), fn, ln, dept, em);
        String adminUser = resolveAdminUsername();
        Log.audit(adminUser, "TEACHER", "CREATE_WITH_ACCOUNT", "Admin " + adminUser + " created teacher with account: " + username + " (Teacher ID: " + newTeacherId + ")");

        // Return the linked student and generated credentials to the caller.
        return new CreatedTeacherAccount(createdTeacher, username, plainPassword);
    }


    // ---------------------------------------------------------------------
    // Students – UPDATE
    // ---------------------------------------------------------------------

    /**
     * Updates an existing student. Returns true if the row is OK after this call.
     * We treat "no-op" as success because MySQL returns 0 affected rows when
     * new values equal existing values.
     */
    public boolean updateStudent(Student updated) throws Exception {
        authorizationService.requireAdmin();
        if (updated == null || updated.id() <= 0) return false;

        String fn = normalizeName(updated.firstName());
        String ln = normalizeName(updated.lastName());
        String em = normalizeEmail(updated.email());

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return false;
        }

        // Attempt UPDATE via DAO. Even if the database reports "no rows changed"
        // because values are identical, we still treat this as success.
        studentDao.update(new Student(updated.id(), updated.accountId(), fn, ln, em));
        String adminUser = resolveAdminUsername();
        Log.audit(adminUser, "STUDENT", "UPDATE", "Admin " + adminUser + " updated student ID: " + updated.id() + " (" + fn + " " + ln + ")");
        return true;
    }

    // ---------------------------------------------------------------------
    // Students – DELETE
    // ---------------------------------------------------------------------

    public boolean deleteStudent(int id) throws Exception {
        authorizationService.requireAdmin();
        if (id <= 0) return false;
        boolean deleted = studentDao.deleteById(id);
        if (deleted) {
            String adminUser = resolveAdminUsername();
            Log.audit(adminUser, "STUDENT", "DELETE", "Admin " + adminUser + " deleted student ID: " + id);
        }
        return deleted;
    }

    // ---------------------------------------------------------------------
    // Students – PASSWORD RESET (via linked account)
    // ---------------------------------------------------------------------

    /**
     * Resets the password for the account linked to the given username.
     * Returns the new plain password so the caller can show it once.
     */
    public String resetStudentPassword(String username) throws Exception {
        authorizationService.requireAdmin();
        if (username == null || username.isBlank()) {
            return null;
        }

        Account acc = accountDao.findByUsername(username);
        if (acc == null) {
            return null;
        }

        String newPassword = generateRandomPassword(8);

        char[] passChars = newPassword.toCharArray();
        byte[] salt = Passwords.newSalt();
        byte[] hash;
        try {
            hash = Passwords.hash(passChars, salt, Passwords.DEFAULT_ITERATIONS);
        } finally {
            java.util.Arrays.fill(passChars, '\0');
        }

        Account updated = new Account(
            acc.id(),
            acc.username(),
            acc.role(),
            acc.email(),
            hash,
            salt,
            Passwords.DEFAULT_ITERATIONS,
            Passwords.ALGO
        );

        boolean ok = accountDao.update(updated);
        return ok ? newPassword : null;
    }

    //teacher
     public boolean updateTeacher(Teacher updated) throws Exception {
        authorizationService.requireAdmin();
        if (updated == null || updated.id() <= 0) return false;

        String fn = normalizeName(updated.firstName());
        String ln = normalizeName(updated.lastName());
        String em = normalizeEmail(updated.email());

        if (!isValidName(fn) || !isValidName(ln) || !isValidEmail(em)) {
            return false;
        }

        // Attempt UPDATE via DAO. Even if the database reports "no rows changed"
        // because values are identical, we still treat this as success.
        String dept = updated.department() == null ? "" : updated.department().trim();
        teacherDao.update(new Teacher(updated.id(), updated.accountId(), fn, ln, dept, em));
        String adminUser = resolveAdminUsername();
        Log.audit(adminUser, "TEACHER", "UPDATE", "Admin " + adminUser + " updated teacher ID: " + updated.id() + " (" + fn + " " + ln + ")");
        return true;
    }

    // ---------------------------------------------------------------------
    // Students – DELETE
    // ---------------------------------------------------------------------

    public boolean deleteTeacher(int id) throws Exception {
        authorizationService.requireAdmin();
        if (id <= 0) return false;
        boolean deleted = teacherDao.deleteById(id);
        if (deleted) {
            String adminUser = resolveAdminUsername();
            Log.audit(adminUser, "TEACHER", "DELETE", "Admin " + adminUser + " deleted teacher ID: " + id);
        }
        return deleted;
    }

    // ---------------------------------------------------------------------
    // Students – PASSWORD RESET (via linked account)
    // ---------------------------------------------------------------------

    /**
     * Resets the password for the account linked to the given username.
     * Returns the new plain password so the caller can show it once.
     */
    public String resetTeacherPassword(String username) throws Exception {
        authorizationService.requireAdmin();
        if (username == null || username.isBlank()) {
            return null;
        }

        Account acc = accountDao.findByUsername(username);
        if (acc == null) {
            return null;
        }

        String newPassword = generateRandomPassword(8);

        char[] passChars = newPassword.toCharArray();
        byte[] salt = Passwords.newSalt();
        byte[] hash;
        try {
            hash = Passwords.hash(passChars, salt, Passwords.DEFAULT_ITERATIONS);
        } finally {
            java.util.Arrays.fill(passChars, '\0');
        }

        Account updated = new Account(
            acc.id(),
            acc.username(),
            acc.role(),
            acc.email(),
            hash,
            salt,
            Passwords.DEFAULT_ITERATIONS,
            Passwords.ALGO
        );

        boolean ok = accountDao.update(updated);
        if (ok) {
            String adminUser = resolveAdminUsername();
            Log.audit(adminUser, "TEACHER", "PASSWORD_RESET", "Admin " + adminUser + " reset password for user: " + username);
        }
        return ok ? newPassword : null;
    }

    // ---------------------------------------------------------------------
    // Helpers – validation & normalization
    // ---------------------------------------------------------------------

    private static String normalizeName(String s) {
        if (s == null) return "";
        String trimmed = s.trim();
        // Forbid digits in names
        if (!trimmed.matches("[A-Za-z\\s-]+")) {
            return "";
        }
        if (trimmed.isEmpty()) return "";
        // Ensure first character is uppercase, rest as-is for now
        return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
    }

    private static String normalizeEmail(String s) {
        return s == null ? "" : s.trim().toLowerCase();
    }

    private static String normalizeQuery(String s) {
        return (s == null || s.isBlank()) ? "" : s.trim();
    }

    private static boolean isValidName(String s) {
        return s != null && !s.isBlank();
    }

    private static boolean isValidEmail(String s) {
        if (s == null || s.isBlank()) return false;
        // Simple beginner-level check; mirrors your UI validation
        return s.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }

    /** Whitelist columns to avoid SQL-injection-by-column-name. */
    private static String sanitizeOrderBy(String orderBy) {
        if (orderBy == null) return "first_name";
        switch (orderBy) {
            case "first_name":
            case "last_name":
            case "email":
                return orderBy;
            default:
                return "first_name";
        }
    }

    // ---------------------------------------------------------------------
    // Helpers – username and password generation
    // ---------------------------------------------------------------------

    /**
     * Generates a username of the form ffll1234 based on first/last name
     * and a 4-digit random suffix. Ensures uniqueness by checking AccountDao.
     */
    private String generateUniqueUsername(String firstName, String lastName) throws Exception {
        String base = (safePart(firstName) + safePart(lastName)).toLowerCase();
        if (base.isEmpty()) {
            base = "user";
        }

        SecureRandom rnd = new SecureRandom();

        while (true) {
            int digits = rnd.nextInt(10_000);
            String suffix = String.format("%04d", digits);
            String candidate = base + suffix;
            if (accountDao.findByUsername(candidate) == null) {
                return candidate;
            }
        }
    }

    private static String safePart(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        if (trimmed.length() >= 2) {
            return trimmed.substring(0, 2);
        }
        return trimmed;
    }

    private static String generateRandomPassword(int length) {
        String upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        String lower = "abcdefghijklmnopqrstuvwxyz";
        String digits = "0123456789";
        String all = upper + lower + digits;

        SecureRandom rnd = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);

        // Ensure at least one of each required character type
        sb.append(upper.charAt(rnd.nextInt(upper.length())));
        sb.append(lower.charAt(rnd.nextInt(lower.length())));
        sb.append(digits.charAt(rnd.nextInt(digits.length())));

        // Fill the remaining characters from the full set
        for (int i = 3; i < length; i++) {
            int idx = rnd.nextInt(all.length());
            sb.append(all.charAt(idx));
        }

        // Simple shuffle so required characters are not always at the front
        for (int i = sb.length() - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            char tmp = sb.charAt(i);
            sb.setCharAt(i, sb.charAt(j));
            sb.setCharAt(j, tmp);
        }

        return sb.toString();
    }
    /** Simple DTO returned to the UI after creating a student + account. */
      public record CreatedTeacherAccount(Teacher teacher,
                                           String username,
                                           String initialPassword) { }

    /** Simple DTO returned to the UI after creating a student + account. */
    public record CreatedStudentAccount(Student student,
                                        String username,
                                        String initialPassword) { }

    /**
     * Resolves the admin username label for audit logging in the form admin:username.
     */
    private String resolveAdminUsername() {
        Account account = Session.getCurrentAccount();
        String base = (account != null && account.username() != null && !account.username().isBlank())
            ? account.username()
            : "admin";
        return "admin:" + base;
    }
}                                        


