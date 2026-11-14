# Swapify v2.0 - Peer-to-Peer Campus Skill Swapping Platform (Java Spring Boot Edition)

> **A modern, mobile-first skill-swapping platform designed specifically for Indian college students (aged 17–25) to exchange skills without money.**
>
> **Backend converted from Node.js/Express to Java 17, Spring Boot 3, and Spring JdbcTemplate (No JPA, No Hibernate).**

---

## 📖 What is Swapify?

**Swapify** enables college students across India to teach what they know and learn what they need through a reciprocal, zero-cost barter model. Students connect locally and nationally to swap knowledge across coding, music, languages, academic subjects, digital design, photography, and competitive exam preparation.

Key design philosophy:
- **Zero Cost**: No subscriptions, coins, or token purchases—pure reciprocity.
- **Student Privacy First**: Public profiles never expose student email addresses.
- **Safe & Moderated**: Built-in reporting, mutual blocking, public safety guidelines, and complete admin moderation.
- **Live Video Learning**: One-click browser-based video calls powered by Jitsi Meet without requiring downloads, API keys, or third-party accounts.
- **Mobile-First Experience**: Fully responsive interface tested on viewports as small as 360px with touch-friendly navigation.

---

## 🛠️ Technology Stack

- **Backend**: Java 17, Spring Boot 3.3.4, Maven Wrapper (`./mvnw` or `.\mvnw.cmd`)
- **Persistence**: MySQL / MariaDB via Spring `JdbcTemplate` with raw SQL prepared statements (HikariCP connection pool)
- **Security**: Spring Security BCryptPasswordEncoder (10 rounds), JJWT (HS384), HttpOnly session cookies (SameSite=Lax)
- **File Storage**: Spring `MultipartFile` avatar uploads (max 2 MB, JPG/PNG only)
- **Frontend**: Vanilla JavaScript (ES6+), HTML5, CSS3 with glassmorphism design (served from `src/main/resources/static/`)
- **Video Calling**: Jitsi Meet integration (`https://meet.jit.si/swapify-<token>`) with 5-gate security validation
- **Backend Architecture**: 100% Java Spring Boot 3 with Spring JdbcTemplate (All Node.js backend code fully retired)

---

## 📦 Project Architecture

```
swapify v2.0/
├── .mvn/                                # Maven wrapper binaries
├── sql/                                 # MySQL database initialization schemas
├── src/
│   └── main/
│       ├── java/com/swapify/
│       │   ├── SwapifyApplication.java  # Spring Boot Main Application entrypoint
│       │   ├── config/                  # WebMvcConfig (static routing), SecurityConfig (BCrypt)
│       │   ├── controller/              # Spring REST Controllers (Auth, Profile, Skill, Search, Match, Swap, Chat, Session, Review, Safety, Notification, Admin, Page)
│       │   ├── exception/               # CustomApiException, GlobalExceptionHandler
│       │   ├── model/                   # Data Models (User, Skill, Category, ReviewItem, BlockedUser, NotificationItem, etc.)
│       │   ├── repository/              # Spring JdbcTemplate Repositories with prepared SQL
│       │   ├── runner/                  # CreateAdminRunner (auto-provisions initial administrator)
│       │   ├── service/                 # Business logic, rate limits, scoring, and validations
│       │   └── util/                    # AuthHelper (JWT cookies), JwtUtil, LoginRateLimiter, MessageRateLimiter
│       └── resources/
│           ├── application.properties   # Database datasource, JWT secret, and upload settings
│           └── static/                  # Frontend HTML, CSS, JavaScript, and asset icons
├── uploads/                             # Local storage directory for student avatars
├── mvnw / mvnw.cmd                      # Cross-platform Maven wrapper scripts
├── pom.xml                              # Maven build dependencies
└── README.md                            # Documentation
```

---

## 🚀 Setup & Installation

### 1. Prerequisites
- **Java Development Kit (JDK)**: Java 17 or higher (`java -version`)
- **MySQL / MariaDB**: Port 3306 running with a database named `swapify_db`
- **Maven**: Optional (bundled Maven wrapper `mvnw` / `mvnw.cmd` is included)

### 2. Database Initialization
Ensure your MySQL server is running on `localhost:3306`, and create the database:
```sql
CREATE DATABASE IF NOT EXISTS swapify_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
If starting fresh, import the schema from `sql/schema.sql`:
```bash
mysql -u root -p swapify_db < sql/schema.sql
```

### 3. Application Configuration
Verify or edit `src/main/resources/application.properties`:
```properties
server.port=5000

spring.datasource.url=jdbc:mysql://localhost:3306/swapify_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8
spring.datasource.username=root
spring.datasource.password=
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

swapify.jwt.secret=swapify_secure_jwt_secret_key_change_this_in_production
swapify.upload.dir=./uploads
```

### 4. Build and Run the Server
Use the included Maven wrapper:

**On Windows (PowerShell / Command Prompt):**
```powershell
.\mvnw.cmd compile
.\mvnw.cmd spring-boot:run
```

**On Linux / macOS:**
```bash
chmod +x ./mvnw
./mvnw compile
./mvnw spring-boot:run
```

The application will start on **`http://localhost:5000`**.

---

## 🔑 Demo Accounts & Credentials

All demo user accounts are pre-seeded with the password: **`Password123!`**  
The administrator account password is: **`AdminPassword123!`**

| Name | Role | Email | Password | Notable Features / Skills |
| :--- | :---: | :--- | :--- | :--- |
| **Swapify Admin** | `admin` | `admin@swapify.in` | `AdminPassword123!` | Full moderation panel, user management, metrics, skill approvals |
| **Riya Sharma** | `user` | `riya@example.com` | `Password123!` | Perfect-match partner; teaches Python, wants Guitar |
| **Aman Verma** | `user` | `aman@example.com` | `Password123!` | Perfect-match partner; teaches Guitar, wants Python |
| **Pooja Patel** | `user` | `pooja@example.com` | `Password123!` | Graphic Design student |
| **Rahul Mehta** | `user` | `rahul@example.com` | `Password123!` | Web Development learner |
| **Sneha Reddy** | `user` | `sneha@example.com` | `Password123!` | UI/UX Designer |

---

## 🌟 Key Features (12 Core Modules)

1. **Authentication & Session Security**:
   - Secure sign up with email format validation, college, and city selection.
   - BCrypt password hashing (10 salt rounds).
   - Generic login failure protection (`"Email or password is wrong"`).
   - Brute-force protection: 5 failed attempts locks login for 10 minutes (HTTP 429).
   - Secure `httpOnly` JWT session cookies (`SameSite=Lax`).

2. **Student Profile & Privacy**:
   - Private editable profile with bio, meeting mode preference, and weekly availability.
   - Visual profile completeness calculation (`40%`, `60%`, `80%`, `100%`) with guided next-step hints.
   - Avatar upload with `MultipartFile` (max 2 MB, JPG/PNG only, SHA-safe renaming).
   - Public profile view strictly omitting email addresses to protect student privacy.

3. **Skills Inventory (Teach & Learn)**:
   - Separate "I can teach" and "I want to learn" lists (capped at 10 skills each).
   - Skill proficiency levels: Beginner, Intermediate, and Advanced.
   - Duplicate prevention within the same list.
   - Skill suggestion mechanism: students can suggest new skills that remain private until approved by an admin.

4. **Browse, Multi-Filter & Search**:
   - Real-time search by student name, college, city, or skill name.
   - Multi-attribute filters: Category, Skill Level, and Meeting Mode.
   - Dynamic sorting: Best Match, Highest Rated, and Newest.
   - Pagination (12 cards per page) with total count indicators.

5. **Smart Match Algorithm**:
   - Plain-English algorithmic scoring:
     - **Perfect Match (100 base score)**: Student A teaches what Student B wants, AND Student B teaches what Student A wants.
     - **One-Way Match (50 base score)**: Student B teaches what Student A wants.
     - **Campus Bonus (+20 points)**: Same college.
     - **City Bonus (+10 points)**: Same city.
     - **Meeting Mode Bonus (+10 points)**: Matching online/in-person preference.
     - **Rating Bonus (+5 to +10 points)**: Based on peer review stars.
   - Human-readable explanation: *"You teach Python, they want Python. They teach Guitar, you want Guitar."*

6. **Swap Proposals & Request Flow**:
   - One-click swap proposal sending with optional personalized intro message.
   - Duplicate proposal prevention.
   - Reciprocal request detection: If Student B sends a proposal to Student A while an inbound proposal from Student A is pending, Swapify detects this, returns HTTP 409 Conflict with `mutual_request_found: true`, and prompts to accept the existing proposal directly.
   - Proposal status workflow: `pending` -> `accepted` / `rejected` / `cancelled`.

7. **Direct Messaging & Chat**:
   - Real-time polling chat room for accepted swap partners.
   - XSS sanitization (HTML escaping) on all incoming messages.
   - Rate limiting: max 20 messages per minute per conversation to prevent spam.
   - Unread message count badges.

8. **Study Sessions & Scheduling**:
   - Session scheduling with date/time, mode (online/campus), and location notes.
   - Mutual confirmation workflow: session starts as `scheduled`, and must be confirmed by the other partner.
   - Past-date scheduling prevention.
   - Rescheduling and cancellation with instant partner notifications.

9. **Secure Jitsi Meet Video Calling**:
   - 1-click video calls with zero third-party account requirements.
   - Protected by 5 security gates:
     1. Authentication check.
     2. Participation check (must be one of the two session participants).
     3. Mode check (session must be `online`).
     4. Confirmation check (session must be confirmed by both partners).
     5. Time window gate: Video call access opens **15 minutes before** the scheduled time and closes **2 hours after**.

10. **Dual-Confirmation Completion & Reviews**:
    - Dual completion gate: both swap partners must independently click "Mark as completed" before the swap is officially completed.
    - 1-to-5 star rating and feedback comment for completed sessions.
    - Dual review gate: only participants of completed sessions can review; exactly one review per participant per session.
    - 24-hour edit window: students can edit their review within 24 hours of submission; locked thereafter.

11. **Safety, Trust & In-App Notifications**:
    - Community Safety guidelines page (`/safety`).
    - Safety report submission (`fake_profile`, `abusive`, `spam`, `unsafe_behaviour`, `other`) with duplicate open report protection.
    - Mutual blocking: blocking another student immediately cancels any active swap proposals and sessions, invalidates video room tokens, and restricts profile views and messages.
    - In-app notification drawer for proposals, confirmations, messages, reviews, and safety alerts with unread badge count in navbar.

12. **Administrator Oversight & Moderation Panel**:
    - Strictly protected with RBAC (`requireAdmin` / HTTP 403 `403.html`).
    - Dashboard overview: total students, new registrations this week, swap volume, completed sessions, pending reports, unapproved skills.
    - Student directory: search, inspect profiles/skills/reports, suspend account, reactivate, or permanently delete.
    - Safety report queue: filter open vs resolved reports, issue formal moderation warnings, suspend violators, or dismiss reports.
    - Curriculum management: approve or reject student-suggested skills, add new skill categories, and rename existing skills.

---

## 🧪 Automated Test Verification

All automated verification test suites from the original project run and pass against the Java Spring Boot server:

```powershell
node scripts/testPhase1.js      # Auth, Profile, Rate Limiting, Privacy (9/9 Passed)
node scripts/testPhase2.js      # Skills Inventory, 10-Skill Limit, Search, Pagination (6/6 Passed)
node scripts/testPhase3.js      # Smart Match Recommendation Engine & Scoring (Passed)
node scripts/testPhase4.js      # Direct Chat, Polling, Message Rate Limits (Passed)
node scripts/testPhase4_5.js    # Jitsi Video Call 5-Gate Security Window (Passed)
node scripts/testPhase5.js      # Reviews, Safety Reports, Blocks, Notifications (34/34 Passed)
node scripts/testPhase6.js      # Admin Dashboard, RBAC, Moderation, Skill Governance (44/44 Passed)
node scripts/testEdgeCases.js   # 6 Critical Platform Edge Cases (18/18 Passed)
node scripts/testFinalDelivery.js # Master Final Delivery Verification (21/21 Passed)
```

---

## 🔒 Security Commitments

- **No SQL Injection**: 100% prepared statements via Spring `JdbcTemplate`.
- **No Plaintext Passwords**: Passwords hashed with BCrypt (10 salt rounds).
- **No Unauthorized Access**: HTTP 401 on unauthenticated access; HTTP 403 on role/privilege mismatch.
- **Student Privacy**: Public profiles omit email addresses, phone numbers, and password hashes.
- **Strict File Uploads**: Max 2 MB, JPEG/PNG validation, secure unique timestamp filenames.
- **Rate Limiting**: Brute-force protection on logins (5 tries / 10 min) and chat messaging (20 msg / min).

---

## 🪙 Credits & Rewards Architecture (Phase A - H)

Swapify includes a fair, non-monetary peer-to-peer **Credits and Rewards** system designed to balance supply and demand between student teachers and learners.

### 📜 Core Rules & Philosophy
1. **Credits are NOT money**: Cannot be bought, sold, gifted, transferred, or cashed out. Stated on `/rules`.
2. **Standard Value**: 1 credit = 30 minutes confirmed session time. Sessions capped at 4 credits. Every skill is valued equally per minute.
3. **Starting Credits**: 8 in total. 5 credits at signup (`signup_bonus`), 3 credits upon 100% profile completeness + teach skill added (`profile_bonus`).
4. **Peer Transfer**: Session completion transfers credits from learner to teacher. Mutual 2-way swaps cancel out.
5. **Pre-request Validation**: Request form previews cost (`"This will cost X credits. You have Y."`).
6. **Small Debt Floor**: Available balance can drop to `-2`. When balance $\le 0$, spending requests are blocked, but students can always accept requests to teach and earn back balance.
7. **24-Hour Verification Window**: Teacher credits stay `pending` for 24 hours before maturing into `available`. Safety reports freeze pending credits immediately.
8. **Earning Bonuses**: In-demand skill (+1), 5-star review (+1), first completed teaching session ever (+2).
9. **Anti-Cheating Guardrails**: Max 8 credits earned/day, max 2 credited sessions between same pair per 7 days, minimum 15 minutes elapsed since scheduled start, blocked/suspended accounts ineligible.
10. **Economic Sink (Profile Boost)**: Costs 5 credits for 7 days. Boosted profiles rank first in directory search with a `⚡ Boosted` badge. Max 1 active boost at a time.
11. **Append-Only Immutable Ledger**: Transactions are never modified or deleted. Errors are resolved strictly through opposite-signed reversing entries.

---

### ⚙️ Central Configuration (`CreditConfig.java`)
All dynamic platform parameters live in one single location:
```java
public int minutesPerCredit = 30;
public int maxCreditsPerSession = 4;
public int signupBonus = 5;
public int profileBonus = 3;
public int demandBonus = 1;
public int reviewBonus = 1;
public int firstSessionBonus = 2;
public int profileBoostCost = 5;
public int profileBoostDays = 7;
public int pendingReleaseHours = 24;
public int minDebtLimit = -2;
public int spendingFloor = 0;
public int maxEarnedPerDay = 8;
public int maxPairSessions7Days = 2;
public int minSessionElapsedMinutes = 15;
```

---

### 🛡️ Edge Cases Handled

| # | Edge Case Scenario | System Handling |
|---|---|---|
| **1** | **Learner balance drops below cost before session completion** | Rule 6 small debt allows balance to drop to `-2`. Learner balance is deducted down to debt floor, teacher still receives full earned credit, and learner is blocked from sending further spending requests until they teach. |
| **2** | **Session cancelled or rescheduled** | Zero credit movement. Credits only transfer when both participants confirm completion. |
| **3** | **Both users click complete at the exact same millisecond** | Handled via `SELECT ... FOR UPDATE` database row locking on both the session and credit account rows, plus unique DB constraint `(session_id, user_id, type)`. Exactly one transfer executes. |
| **4** | **User blocked, suspended, or reported with pending credits** | Safety report or block immediately freezes all pending credits between the pair (`status = 'frozen'`). Scheduled release job skips frozen transactions until admin moderation. |
| **5** | **Admin reverses credits that were already spent** | Reversal row with `-amount` is appended to ledger. Available balance drops into negative (e.g. `-4`). User must teach to restore balance above 0. |
| **6** | **Daily cap reached mid-session** | Capped at `CreditConfig.maxEarnedPerDay` (8 credits). If user has 7 credits and session awards 2, user receives 1 credit with an explanatory reason in the ledger. |
| **7** | **Review edited or deleted after review bonus** | Idempotency guard on `(session_id, user_id, 'review_bonus')` prevents re-award. Review deletion cancels pending bonus before 24-hour maturation. |
| **8** | **Time zone differences across students** | Database stores all timestamps in UTC epoch (`TIMESTAMP` / `Instant.now()`). Comparisons evaluate against `NOW()` on the database server. Frontend renders in student's local browser timezone. |
| **9** | **Wanted post expires with a pending swap proposal** | Post is marked `expired` on public board; existing swap proposal and scheduled session continue without disruption. |
| **10** | **User at -2 receives refund or reversal** | Reversal adds `+amount` to available balance, restoring balance (e.g. from `-2` to `+2`), lifting the spending hold. |

---

### 🔒 Security Checklist

| Check | Requirement | Result |
|---|---|:---:|
| **SEC-1** | Server-side balance validation on every spend/boost/request | **PASS** |
| **SEC-2** | Users can never set their own balance, level, or badges | **PASS** |
| **SEC-3** | 100% prepared SQL statements via `JdbcTemplate` (Zero SQL injection) | **PASS** |
| **SEC-4** | Transactional database row locks (`SELECT ... FOR UPDATE`) prevent race conditions | **PASS** |
| **SEC-5** | Admin endpoints strictly protected by `authHelper.requireAdmin()` (HTTP 401/403) | **PASS** |
| **SEC-6** | Mandatory audit reasons permanently logged for all admin adjustments and reversals | **PASS** |
| **SEC-7** | Public student profiles strictly omit credit balances and ledgers | **PASS** |
| **SEC-8** | Idempotent unique constraints on `(session_id, user_id, type)` prevent double payouts | **PASS** |

---

## 📄 License

Educational open-source project developed for peer-to-peer campus knowledge exchange.
