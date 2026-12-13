# Expense Tracker

A web-based expense tracker built with plain Java, JDBC and SQLite. No frameworks.

## Features
- Add, edit and delete expenses
- Monthly total and category-wise totals using SQL aggregate queries
- HTML templates with a responsive CSS interface
- Protection against SQL injection (PreparedStatement) and XSS (output escaping)

## Tech Stack
Java, JDBC, SQLite, HTML, CSS, Java built-in HTTP server

## Project Structure
- `src/`: Java code (Expense, Database, ExpenseDAO, WebApp)
- `web/`: HTML templates and CSS

## How to Run
1. Install JDK 17 or higher
2. Add the `sqlite-jdbc` library to the project
3. Run `WebApp.java`
4. Open http://localhost:8080

## Screenshots## Screenshots
![Home page](screenshots/home.png)
![Edit page](screenshots/edit.png)
