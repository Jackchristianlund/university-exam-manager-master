-- ============================================
-- University Exam Manager – Single SQL Setup
-- Clean schema + minimal seed (3 accounts)
-- With DATE defaults (CURRENT_DATE) for safer inserts
-- ============================================

-- 1) App DB user (local dev)
CREATE USER IF NOT EXISTS 'student'@'localhost' IDENTIFIED BY 'student';

-- 2) Fresh database
DROP DATABASE IF EXISTS university_exam_db;
CREATE DATABASE university_exam_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 3) Grant privileges
GRANT ALL PRIVILEGES ON university_exam_db.* TO 'student'@'localhost';
FLUSH PRIVILEGES;

-- 4) Use database
USE university_exam_db;

-- ============================================
-- Tables
-- ============================================

-- account: login credentials (PBKDF2)
CREATE TABLE account (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(191) NOT NULL UNIQUE,
  role          ENUM('ADMIN','TEACHER','STUDENT') NOT NULL,
  email         VARCHAR(150) DEFAULT NULL,
  password_hash VARBINARY(32) NOT NULL,  -- 256-bit PBKDF2
  salt          VARBINARY(16) NOT NULL,  -- 128-bit salt
  iterations    INT NOT NULL,            -- e.g., 65536
  algo          VARCHAR(50) NOT NULL     -- e.g., PBKDF2WithHmacSHA256
);

-- admin: one-to-one with account (required)
CREATE TABLE admin (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    account_id INT NOT NULL UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    email      VARCHAR(150) NOT NULL UNIQUE,
    CONSTRAINT fk_admin_account
      FOREIGN KEY (account_id) REFERENCES account(id)
      ON UPDATE CASCADE ON DELETE CASCADE
);

-- teacher: optional link to account
CREATE TABLE teacher (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    account_id INT NULL UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    department VARCHAR(100) NOT NULL,
    email      VARCHAR(150) NOT NULL UNIQUE,
    CONSTRAINT fk_teacher_account
      FOREIGN KEY (account_id) REFERENCES account(id)
      ON UPDATE CASCADE ON DELETE SET NULL
);

-- student: optional link to account; year/term computed
CREATE TABLE student (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    account_id      INT NULL UNIQUE,
    first_name      VARCHAR(100) NOT NULL,
    last_name       VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    enrollment_date DATE NOT NULL DEFAULT (CURRENT_DATE),
    enrollment_year INT  GENERATED ALWAYS AS (YEAR(enrollment_date)) STORED,
    enrollment_term VARCHAR(3)
      GENERATED ALWAYS AS (
        CASE
          WHEN MONTH(enrollment_date)=1 THEN 'JAN'
          WHEN MONTH(enrollment_date)=8 THEN 'AUG'
          ELSE NULL
        END
      ) VIRTUAL,
    CONSTRAINT fk_student_account
      FOREIGN KEY (account_id) REFERENCES account(id)
      ON UPDATE CASCADE ON DELETE SET NULL
);

-- course: optionally taught by a teacher, belongs to a semester/year
CREATE TABLE course (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    course_code   VARCHAR(20) NOT NULL UNIQUE,
    title         VARCHAR(150) NOT NULL,
    credits       INT NOT NULL,
    semester      ENUM('SPRING','AUTUMN') NOT NULL,
    semester_year INT NOT NULL,
    teacher_id    INT NULL,
    CONSTRAINT fk_course_teacher
      FOREIGN KEY (teacher_id) REFERENCES teacher(id)
      ON UPDATE CASCADE ON DELETE SET NULL
);

-- student_course_enrollment: student ↔ course (M:N) with enrollment date
CREATE TABLE student_course_enrollment (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    student_id      INT NOT NULL,
    course_id       INT NOT NULL,
    enrollment_date DATE NOT NULL DEFAULT (CURRENT_DATE),
    CONSTRAINT fk_enrollment_student
      FOREIGN KEY (student_id) REFERENCES student(id)
      ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_enrollment_course
      FOREIGN KEY (course_id) REFERENCES course(id)
      ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT uq_enrollment UNIQUE (student_id, course_id)
);

-- room: physical rooms where exams/courses can be held
CREATE TABLE room (
  id               INT AUTO_INCREMENT PRIMARY KEY,
  room_code        VARCHAR(20) NOT NULL UNIQUE,
  room_name        VARCHAR(100) NOT NULL,
  seating_capacity INT NOT NULL
);

-- exam: course-level exam event (scheduled by admin/teacher)
CREATE TABLE exam (
  id        INT AUTO_INCREMENT PRIMARY KEY,
  course_id INT NOT NULL,
  room_id   INT NOT NULL,
  exam_date DATE NOT NULL DEFAULT (CURRENT_DATE),
  CONSTRAINT fk_exam_course
    FOREIGN KEY (course_id) REFERENCES course(id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_exam_room
    FOREIGN KEY (room_id) REFERENCES room(id)
    ON UPDATE CASCADE ON DELETE RESTRICT
);

-- student_exam_registration: which students are registered to which exams, with optional grade
CREATE TABLE student_exam_registration (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  student_id INT NOT NULL,
  exam_id    INT NOT NULL,
  grade      ENUM('A','B','C','D','E','F') NULL,
  CONSTRAINT fk_examreg_student
    FOREIGN KEY (student_id) REFERENCES student(id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_examreg_exam
    FOREIGN KEY (exam_id) REFERENCES exam(id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT uq_examreg UNIQUE (student_id, exam_id)
);


-- ============================================
-- Indexes (light & useful)
-- ============================================
CREATE INDEX ix_account_role        ON account(role);
CREATE INDEX ix_student_year_term   ON student(enrollment_year, enrollment_term);
CREATE INDEX ix_course_teacher      ON course(teacher_id);
CREATE INDEX ix_enrollment_student  ON student_course_enrollment(student_id);
CREATE INDEX ix_enrollment_course   ON student_course_enrollment(course_id);
CREATE INDEX ix_exam_course         ON exam(course_id);
CREATE INDEX ix_exam_room           ON exam(room_id);
CREATE INDEX ix_examreg_student     ON student_exam_registration(student_id);
CREATE INDEX ix_examreg_exam        ON student_exam_registration(exam_id);
CREATE INDEX ix_room_capacity       ON room(seating_capacity);


-- ============================================
-- Minimal Seed (3 accounts + profiles)
-- Passwords: Admin123!, Teacher123!, Student123!
-- ============================================

-- Dummy credentials for non-login accounts (32 zero-byte hash, 16 zero-byte salt)
-- These accounts are NOT meant for login, only for relations/sorting.
SET @dummy_hash = UNHEX('0000000000000000000000000000000000000000000000000000000000000000');
SET @dummy_salt = UNHEX('00000000000000000000000000000000');

INSERT INTO account (username, role, email, password_hash, salt, iterations, algo) VALUES
('admin',   'ADMIN', 'john.admin@university.edu',
 FROM_BASE64('XJI/zmhKQaFhVdOmlvzoDIOogdzFW+M5wES36ptw0F4='),
 FROM_BASE64('j2o7nF0uHwChssPU5fYHGA=='),
 65536, 'PBKDF2WithHmacSHA256'),
('teacher', 'TEACHER', NULL,
 FROM_BASE64('7FtJL7UyupXvbkWa5XcHiVZw9GM6OEzVHGCVY1Croo4='),
 FROM_BASE64('c6f3IQ33TbXJuSIjPX7szg=='),
 65536, 'PBKDF2WithHmacSHA256'),
('student', 'STUDENT', NULL,
 FROM_BASE64('AMFlwpyLKQVYW23y+TKEnmx5qT878Z37xigGA0enjig='),
 FROM_BASE64('pe06fOXvNB9JxEQLiyUgnw=='),
 65536, 'PBKDF2WithHmacSHA256');

-- Additional teacher accounts (dummy credentials, for sorting/relations only)
INSERT INTO account (username, role, email, password_hash, salt, iterations, algo) VALUES
('ejohnson4821',  'TEACHER', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('mbrown9374',    'TEACHER', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('sandersen3168', 'TEACHER', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('lhansen7503',   'TEACHER', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY');

-- Additional student accounts (dummy credentials, for sorting/relations only)
INSERT INTO account (username, role, email, password_hash, salt, iterations, algo) VALUES
('onilsen5294',   'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('elarsen8047',   'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('nkristian1630', 'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('molsen9472',    'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('wjohansen3159', 'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('nkarlsen6802',  'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('lberg2705',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('esolberg4983',  'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('hdahl7216',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('ilunde1538',    'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('jmoen6904',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('aruud8471',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('fhagen2309',    'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('sholm9752',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('alie4620',      'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('istrand5813',   'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('jmyhre7048',    'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('thsorensen3961','STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('meriksen8195',  'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
-- Extra 10 students (dummy accounts)
('hvoldsen2846',  'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('kberntsen6712', 'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('tmoe4398',      'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('llund4035',     'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('akristoff6719', 'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('rhaugen9521',   'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('bjensen1184',   'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('mgundersen5609','STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('ssimonsen3470', 'STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY'),
('dhenriksen8032','STUDENT', NULL, @dummy_hash, @dummy_salt, 0, 'DUMMY');

-- Profiles mapped to the three primary login accounts
INSERT INTO admin (account_id, first_name, last_name, email)
VALUES (1, 'John', 'Admin', 'john.admin@university.edu');

-- Teacher profiles mapped to teacher accounts (1 login + 4 dummy accounts)
INSERT INTO teacher (account_id, first_name, last_name, department, email) VALUES
(2,  'Tom',   'Teacher',  'Computer Science', 'tom.teacher@university.edu'),  -- login teacher
(4,  'Emily', 'Johnson',  'Computer Science', 'emily.johnson@university.edu'),
(5,  'Michael','Brown',   'Mathematics',      'michael.brown@university.edu'),
(6,  'Sophia','Andersen', 'Physics',          'sophia.andersen@university.edu'),
(7,  'Lars',  'Hansen',   'Informatics',      'lars.hansen@university.edu');

-- Student profiles mapped to student accounts (1 login + 19 dummy accounts)
INSERT INTO student (account_id, first_name, last_name, email) VALUES
(3,  'Sara',   'Student',   'sara.student@university.edu'),  -- login student
(8,  'Oliver', 'Nilsen',    'oliver.nilsen@university.edu'),
(9,  'Emma',   'Larsen',    'emma.larsen@university.edu'),
(10, 'Noah',   'Kristiansen','noah.kristiansen@university.edu'),
(11, 'Mia',    'Olsen',     'mia.olsen@university.edu'),
(12, 'William','Johansen',  'william.johansen@university.edu'),
(13, 'Nora',   'Karlsen',   'nora.karlsen@university.edu'),
(14, 'Lucas',  'Berg',      'lucas.berg@university.edu'),
(15, 'Ella',   'Solberg',   'ella.solberg@university.edu'),
(16, 'Henrik', 'Dahl',      'henrik.dahl@university.edu'),
(17, 'Ingrid', 'Lunde',     'ingrid.lunde@university.edu'),
(18, 'Jakob',  'Moen',      'jakob.moen@university.edu'),
(19, 'Amalie', 'Ruud',      'amalie.ruud@university.edu'),
(20, 'Filip',  'Hagen',     'filip.hagen@university.edu'),
(21, 'Sofie',  'Holm',      'sofie.holm@university.edu'),
(22, 'Aksel',  'Lie',       'aksel.lie@university.edu'),
(23, 'Ida',    'Strand',    'ida.strand@university.edu'),
(24, 'Jonas',  'Myhre',     'jonas.myhre@university.edu'),
(25, 'Thea',   'Sorensen',  'thea.sorensen@university.edu'),
(26, 'Markus', 'Eriksen',   'markus.eriksen@university.edu'),
-- Extra 10 students (accounts 27-36)
(27, 'Hanna',   'Voldsen',   'hanna.voldsen@university.edu'),
(28, 'Karl',    'Berntsen',  'karl.berntsen@university.edu'),
(29, 'Tobias',  'Moe',       'tobias.moe@university.edu'),
(30, 'Lene',    'Lund',      'lene.lund@university.edu'),
(31, 'Amund',   'Kristoff',  'amund.kristoff@university.edu'),
(32, 'Rikke',   'Haugen',    'rikke.haugen@university.edu'),
(33, 'Bjarne',  'Jensen',    'bjarne.jensen@university.edu'),
(34, 'Marius',  'Gundersen', 'marius.gundersen@university.edu'),
(35, 'Silje',   'Simonsen',  'silje.simonsen@university.edu'),
(36, 'Daniel',  'Henriksen', 'daniel.henriksen@university.edu');

-- Five rooms
INSERT INTO room (room_code, room_name, seating_capacity) VALUES
('R101', 'Auditorium 1', 120),
('R102', 'Auditorium 2', 100),
('R201', 'Lecture Hall A', 80),
('R202', 'Lecture Hall B', 60),
('R301', 'Seminar Room', 40);

-- ============================================
-- Demo courses and exams
-- 10 courses, each with one exam
-- - 5 past exams (Autumn 2024)
-- - 5 future exams (Spring 2026)
-- ============================================

-- Courses taught by the seeded teachers (teacher ids 1-5)
INSERT INTO course (course_code, title, credits, semester, semester_year, teacher_id) VALUES
('CS101', 'Introduction to Programming',         10, 'AUTUMN', 2024, 1),
('CS102', 'Data Structures and Algorithms',      10, 'AUTUMN', 2024, 2),
('MA101', 'Discrete Mathematics',                10, 'AUTUMN', 2024, 3),
('PH101', 'Classical Mechanics',                 10, 'AUTUMN', 2024, 4),
('INF101','Introduction to Informatics',         10, 'AUTUMN', 2024, 5),
('CS201', 'Object-Oriented Programming',         10, 'SPRING', 2026, 1),
('CS202', 'Database Systems',                    10, 'SPRING', 2026, 2),
('MA201', 'Linear Algebra',                      10, 'SPRING', 2026, 3),
('PH201', 'Electromagnetism',                    10, 'SPRING', 2026, 4),
('INF201','Software Engineering Fundamentals',   10, 'SPRING', 2026, 5);

-- Exams: one per course
-- Past exams (Autumn 2024) - use rooms R101-R201
INSERT INTO exam (course_id, room_id, exam_date) VALUES
(1, 1, '2024-10-15'),  -- CS101, Auditorium 1
(2, 2, '2024-11-01'),  -- CS102, Auditorium 2
(3, 3, '2024-11-20'),  -- MA101, Lecture Hall A
(4, 4, '2024-12-05'),  -- PH101, Lecture Hall B
(5, 5, '2024-12-15');  -- INF101, Seminar Room

-- Future exams (Spring 2026) - reuse rooms
INSERT INTO exam (course_id, room_id, exam_date) VALUES
(6, 1, '2026-04-10'),  -- CS201, Auditorium 1
(7, 2, '2026-05-05'),  -- CS202, Auditorium 2
(8, 3, '2026-05-20'),  -- MA201, Lecture Hall A
(9, 4, '2026-06-01'),  -- PH201, Lecture Hall B
(10,5, '2026-06-15');  -- INF201, Seminar Room

-- ============================================
-- Demo enrollments and grades
-- - Enroll several students per course
-- - Past exams (courses 1-5) also get grades
-- ============================================

-- Simple enrollment pattern:
--  - Course 1: students 1-5
--  - Course 2: students 6-10
--  - Course 3: students 11-15
--  - Course 4: students 16-20
--  - Course 5: students 1-10
--  - Course 6-10: a mix of students 1-10

INSERT INTO student_course_enrollment (student_id, course_id, enrollment_date) VALUES
-- Course 1 (CS101)
(1, 1, '2024-08-15'),
(2, 1, '2024-08-15'),
(3, 1, '2024-08-16'),
(4, 1, '2024-08-16'),
(5, 1, '2024-08-17'),
-- Course 2 (CS102)
(6, 2, '2024-08-15'),
(7, 2, '2024-08-15'),
(8, 2, '2024-08-16'),
(9, 2, '2024-08-16'),
(10,2, '2024-08-17'),
-- Course 3 (MA101)
(11,3, '2024-08-15'),
(12,3, '2024-08-15'),
(13,3, '2024-08-16'),
(14,3, '2024-08-16'),
(15,3, '2024-08-17'),
-- Course 4 (PH101)
(16,4, '2024-08-15'),
(17,4, '2024-08-15'),
(18,4, '2024-08-16'),
(19,4, '2024-08-16'),
(20,4, '2024-08-17'),
-- Course 5 (INF101) - mix of first 10 students
(1, 5, '2024-08-20'),
(2, 5, '2024-08-20'),
(3, 5, '2024-08-21'),
(4, 5, '2024-08-21'),
(5, 5, '2024-08-22'),
(6, 5, '2024-08-20'),
(7, 5, '2024-08-20'),
(8, 5, '2024-08-21'),
(9, 5, '2024-08-21'),
(10,5, '2024-08-22'),
-- Future courses (CS201, CS202, MA201, PH201, INF201)
-- A smaller set of enrollments so My Courses / Exam Registration have data
(1, 6, '2026-01-15'),
(2, 6, '2026-01-15'),
(3, 7, '2026-01-16'),
(4, 7, '2026-01-16'),
(5, 8, '2026-01-17'),
(6, 8, '2026-01-17'),
(7, 9, '2026-01-18'),
(8, 9, '2026-01-18'),
(9,10, '2026-01-19'),
(10,10,'2026-01-19');

-- Exam registrations and grades for past exams
-- Exams 1-5 correspond to courses 1-5 (Autumn 2024)
-- Use a spread of grades A-F

INSERT INTO student_exam_registration (student_id, exam_id, grade) VALUES
-- Exam 1 (CS101)
(1, 1, 'A'),
(2, 1, 'B'),
(3, 1, 'C'),
(4, 1, 'D'),
(5, 1, 'E'),
-- Exam 2 (CS102)
(6, 2, 'B'),
(7, 2, 'A'),
(8, 2, 'C'),
(9, 2, 'D'),
(10,2, 'F'),
-- Exam 3 (MA101)
(11,3, 'C'),
(12,3, 'B'),
(13,3, 'A'),
(14,3, 'D'),
(15,3, 'E'),
-- Exam 4 (PH101)
(16,4, 'A'),
(17,4, 'A'),
(18,4, 'B'),
(19,4, 'C'),
(20,4, 'D'),
-- Exam 5 (INF101) - mix of first 10 students
(1, 5, 'B'),
(2, 5, 'C'),
(3, 5, 'D'),
(4, 5, 'E'),
(5, 5, 'F'),
(6, 5, 'A'),
(7, 5, 'B'),
(8, 5, 'C'),
(9, 5, 'D'),

-- Extra 10 students (ids 21-30) enrolled and graded in past exams
-- Course 1 / Exam 1
 (21, 1, 'B'),
 (22, 1, 'C'),
 (23, 1, 'A'),
 (24, 1, 'D'),
 (25, 1, 'E'),
-- Course 2 / Exam 2
 (26, 2, 'B'),
 (27, 2, 'C'),
 (28, 2, 'D'),
 (29, 2, 'A'),
 (30, 2, 'F');

