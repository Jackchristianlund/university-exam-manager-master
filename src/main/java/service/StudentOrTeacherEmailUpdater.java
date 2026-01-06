package service;

import auth.Session;
import dao.AccountDao;
import dao.StudentDao;
import dao.TeacherDao;
import dao.impl.AccountDaoJdbc;
import dao.impl.StudentDaoJdbc;
import dao.impl.TeacherDaoJdbc;
import model.Account;
import model.Student;
import model.Teacher;

/**
 * Small helper used by the profile dialog to update the
 * email address for the currently logged in user.
 *
 * Responsibilities:
 * - Look at the current Session account
 * - If the role is STUDENT, update the matching student row
 * - If the role is TEACHER, update the matching teacher row
 * - If the role is ADMIN, update the account email only
 *
 * This keeps MainMenuController focused on UI concerns while the
 * actual persistence logic stays in the service/dao layer.
 *
 * @author Paulina Praska
 */
public final class StudentOrTeacherEmailUpdater {

    private static final StudentDao STUDENT_DAO = new StudentDaoJdbc();
    private static final TeacherDao TEACHER_DAO = new TeacherDaoJdbc();
    private static final AccountDao ACCOUNT_DAO = new AccountDaoJdbc();

    private StudentOrTeacherEmailUpdater() {
        // utility class
    }

    /**
     * Updates the email field in the student/teacher table for the
     * currently logged-in user, if applicable.
     *
     * @param newEmail - normalized, validated email address
     * @throws Exception - if DAO operations fail
     */
    public static void updateEmailForCurrentUser(String newEmail) throws Exception {
        Account account = Session.getCurrentAccount();
        if (account == null) {
            return;
        }

        String role = account.role();
        int accountId = account.id();

        if (role == null) {
            return;
        }

        if ("STUDENT".equalsIgnoreCase(role)) {
            // Find the student row with this account id, update email
            for (Student s : STUDENT_DAO.findPage(Integer.MAX_VALUE, 0, "first_name", true)) {
                if (s.accountId() == accountId) {
                    Student updated = new Student(s.id(), s.accountId(), s.firstName(), s.lastName(), newEmail);
                    STUDENT_DAO.update(updated);
                    break;
                }
            }
        } else if ("TEACHER".equalsIgnoreCase(role)) {
            // Find the teacher row with this account id, update email
            for (Teacher t : TEACHER_DAO.findPage(Integer.MAX_VALUE, 0, "first_name", true)) {
                if (t.accountId() == accountId) {
                    Teacher updated = new Teacher(t.id(), t.accountId(), t.firstName(), t.lastName(), t.department(), newEmail);
                    TEACHER_DAO.update(updated);
                    break;
                }
            }
        } else if ("ADMIN".equalsIgnoreCase(role)) {
            // Admin email is stored on the account row.
            Account updated = new Account(
                    account.id(),
                    account.username(),
                    account.role(),
                    newEmail,
                    account.passwordHash(),
                    account.salt(),
                    account.iterations(),
                    account.algo()
            );
            ACCOUNT_DAO.update(updated);
            // Keep Session in sync so any future use of the account sees the new email
            Session.setCurrentAccount(updated);
        }
    }
}
