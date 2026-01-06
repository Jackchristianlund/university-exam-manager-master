University Exam Manager 2025 V1.0

user credentials:

username: admin
password: Admin123!
username: teacher
password: Teacher123!
username: student
password: Student123

Build the java documentation from the project root with:

Open a new terminal → paste the command below and press Enter
mvn -q javadoc:javadoc

Afterwards you will find the HTML documentation here, OUTSIDE the src folder:

index.html
In VS Code: right‑click index.html → "Reveal in File Explorer" → double‑click the file (or "Open with" → Chrome).
The browser will open university.exam.manager/module-summary.html where you can click into packages like auth, db, service and see documented classes such as auth.Passwords, db.Db and service.AdminService.

Filepath should be something like \target\reports\apidocs\index.html

mvn javafx:run