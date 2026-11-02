-- ==============================================================
-- Swapify Rich Demo Seed Data (Phase 7 Final Delivery)
-- 9 Categories, 21 Skills (including 1 pending), 10 Students + 1 Admin,
-- 6 Swap Requests, 3 Active Chats with Messages,
-- 2 Completed Sessions with Peer Reviews, 1 Upcoming Session,
-- 1 Open Safety Report for Admin Moderation, Sample Notifications.
-- Default student password: Password123!
-- Administrator password:   AdminPassword123! (admin@swapify.in)
-- ==============================================================

USE swapify_db;

-- Disable foreign key checks for clean truncation and seeding
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE reviews;
TRUNCATE TABLE messages;
TRUNCATE TABLE sessions;
TRUNCATE TABLE swap_requests;
TRUNCATE TABLE user_skills;
TRUNCATE TABLE reports;
TRUNCATE TABLE blocks;
TRUNCATE TABLE notifications;
TRUNCATE TABLE skills;
TRUNCATE TABLE categories;
TRUNCATE TABLE users;

-- ==============================================================
-- 1. Users (10 Students + 1 Platform Administrator)
-- Password for students (1-10): Password123!
-- Password for admin (99):      AdminPassword123!
-- ==============================================================
INSERT INTO users (id, name, email, password_hash, role, college, city, bio, photo_url, availability, meeting_mode, status) VALUES
  (1, 'Riya Sharma', 'riya@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'Delhi University', 'New Delhi', 'CS 3rd year student who loves building backend tools. Always wanted to learn acoustic guitar chords for college fest!', NULL, 'Weekdays after 6 PM, Saturdays anytime', 'both', 'active'),
  (2, 'Aman Verma', 'aman@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'IIT Delhi', 'New Delhi', 'Guitarist in the college band. Looking to learn Python for automation scripts and data analysis.', NULL, 'Weekends 10 AM - 4 PM', 'both', 'active'),
  (3, 'Pooja Patel', 'pooja@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'NID Ahmedabad', 'Ahmedabad', 'Design student passionate about Figma UI/UX, design tokens, and user research. Want to convert designs to real HTML/CSS.', NULL, 'Saturday and Sunday', 'online', 'active'),
  (4, 'Rahul Mehta', 'rahul@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'COEP Pune', 'Pune', 'Frontend developer building responsive web apps with HTML, CSS & vanilla JS. Need design guidance in Figma.', NULL, 'Evenings after 7 PM', 'online', 'active'),
  (5, 'Sneha Reddy', 'sneha@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'BITS Pilani', 'Hyderabad', 'DSA competitive programmer. Planning a student semester exchange in France next year and want basic conversational French!', NULL, 'Weekends anytime', 'both', 'active'),
  (6, 'Vikram Singh', 'vikram@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'St. Xavier College', 'Mumbai', 'Bilingual student and native-level French speaker. Aspiring tech creator looking to master Premiere Pro video editing.', NULL, 'Tuesday and Thursday evenings', 'both', 'active'),
  (7, 'Ananya Iyer', 'ananya@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'Christ University', 'Bengaluru', 'Video editor and visual storyteller. Looking to polish public speaking and overcome stage fright before college finals.', NULL, 'Friday and Saturday', 'both', 'active'),
  (8, 'Rohan Gupta', 'rohan@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'Panjab University', 'Chandigarh', 'Debate society leader and podium speaker. Need help clearing College Calculus and Linear Algebra fundamentals.', NULL, 'Monday and Wednesday 5 PM', 'both', 'active'),
  (9, 'Neha Joshi', 'neha@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'Symbiosis College', 'Pune', 'Digital marketing lead running campus pages. Seeking peace of mind and healthy posture through morning yoga & meditation.', NULL, 'Morning 7 AM - 9 AM', 'online', 'active'),
  (10, 'Kabir Das', 'kabir@example.com', '$2b$10$/uLOY/isgttruVOdTmMto.vHpmwD.xUno2dlDjIqD4OR1RfDPXpyC', 'user', 'Ashoka University', 'Sonipat', 'Yoga practitioner for 4 years. Wanting to learn manual DSLR photography and creative framing.', NULL, 'Sundays full day', 'both', 'active'),
  -- Platform Administrator Account
  (99, 'Swapify Admin', 'admin@swapify.in', '$2b$10$oFmeDKtDnipSJ.4ta6n6GuCPZ.rQuit3pnjz6WCco5USUrQGxSawS', 'admin', 'Swapify HQ', 'New Delhi', 'Platform Administrator & Community Safety Lead', NULL, 'Full-time', 'both', 'active');

-- ==============================================================
-- 2. Categories
-- ==============================================================
INSERT INTO categories (id, name) VALUES
  (1, 'Programming & Tech'),
  (2, 'Music & Instruments'),
  (3, 'Design & Creative Arts'),
  (4, 'Languages & Communication'),
  (5, 'Academics & Science'),
  (6, 'Photography & Video'),
  (7, 'Fitness & Yoga'),
  (8, 'Business & Marketing'),
  (9, 'Culinary & Cooking');

-- ==============================================================
-- 3. Skills
-- ==============================================================
INSERT INTO skills (id, name, category_id, is_approved, suggested_by) VALUES
  (1, 'Python Programming', 1, TRUE, NULL),
  (2, 'Web Development (HTML/CSS/JS)', 1, TRUE, NULL),
  (3, 'Data Structures & Algorithms', 1, TRUE, NULL),
  (4, 'Mobile App Development', 1, TRUE, NULL),
  (5, 'Acoustic Guitar', 2, TRUE, NULL),
  (6, 'Keyboard & Piano', 2, TRUE, NULL),
  (7, 'UI/UX & Graphic Design', 3, TRUE, NULL),
  (8, 'Digital Illustration', 3, TRUE, NULL),
  (9, 'Spoken English & GD Prep', 4, TRUE, NULL),
  (10, 'Conversational French', 4, TRUE, NULL),
  (11, 'Conversational German', 4, TRUE, NULL),
  (12, 'College Mathematics', 5, TRUE, NULL),
  (13, 'Physics Fundamentals', 5, TRUE, NULL),
  (14, 'DSLR Photography', 6, TRUE, NULL),
  (15, 'Video Editing', 6, TRUE, NULL),
  (16, 'Yoga & Meditation', 7, TRUE, NULL),
  (17, 'Calisthenics & Strength Training', 7, TRUE, NULL),
  (18, 'Digital Marketing & SEO', 8, TRUE, NULL),
  (19, 'Public Speaking & Presentation', 4, TRUE, NULL),
  (20, 'Baking & Pastry Basics', 9, TRUE, NULL),
  -- 21: Pending skill suggested by student (Neha) for Admin Approval demonstration
  (21, 'Generative AI & Prompt Engineering', 1, FALSE, 9);

-- ==============================================================
-- 4. User Skills (Teaches and Learns)
-- ==============================================================
INSERT INTO user_skills (user_id, skill_id, type, level, description) VALUES
  -- Riya (1): Teaches Python, Learns Guitar
  (1, 1, 'teach', 'advanced', 'Proficient in Python basics, OOP, scripting, Pandas, and clean code.'),
  (1, 5, 'learn', 'beginner', 'Want to learn open chords, strumming patterns, and songs on acoustic guitar.'),
  -- Aman (2): Teaches Guitar, Learns Python
  (2, 5, 'teach', 'intermediate', 'Can teach chords, fingerstyle, rhythm strumming, and tab reading.'),
  (2, 1, 'learn', 'beginner', 'Want to understand basic syntax, loops, and automation scripts with Python.'),
  -- Pooja (3): Teaches UI/UX, Learns Web Dev
  (3, 7, 'teach', 'advanced', 'Wireframing, user flows, typography hierarchy, and interactive Figma prototypes.'),
  (3, 2, 'learn', 'beginner', 'Want to turn my Figma designs into clean HTML and responsive CSS.'),
  -- Rahul (4): Teaches Web Dev, Learns UI/UX
  (4, 2, 'teach', 'advanced', 'Semantic HTML5, CSS Flexbox/Grid, and vanilla JavaScript DOM manipulation.'),
  (4, 7, 'learn', 'intermediate', 'Want to master design systems, spacing tokens, and user research methods.'),
  -- Sneha (5): Teaches DSA, Learns French
  (5, 3, 'teach', 'advanced', 'Binary trees, graphs, dynamic programming, and LeetCode problem patterns.'),
  (5, 10, 'learn', 'beginner', 'Conversational French for daily survival and student visa exchange.'),
  -- Vikram (6): Teaches French, Learns Video Editing
  (6, 10, 'teach', 'advanced', 'Native French pronunciation, daily conversation, and essential grammar.'),
  (6, 15, 'learn', 'beginner', 'Premiere Pro basics: timeline cutting, audio leveling, and simple transitions.'),
  -- Ananya (7): Teaches Video Editing, Learns Public Speaking
  (7, 15, 'teach', 'intermediate', 'DaVinci Resolve & Premiere workflows, pacing, and color grading.'),
  (7, 19, 'learn', 'beginner', 'Want to gain confidence speaking in front of crowds and structured debate.'),
  -- Rohan (8): Teaches Public Speaking, Learns College Math
  (8, 19, 'teach', 'advanced', 'Voice modulation, body language, hook construction, and speech structuring.'),
  (8, 12, 'learn', 'beginner', 'Need step-by-step help with derivatives, integrals, and matrix transformations.'),
  -- Neha (9): Teaches Digital Marketing, Learns Yoga
  (9, 18, 'teach', 'intermediate', 'Social media engagement, Instagram growth strategies, and basic SEO.'),
  (9, 16, 'learn', 'beginner', 'Pranayama breathing techniques, stress relief, and beginner morning yoga.'),
  -- Kabir (10): Teaches Yoga, Learns Photography
  (10, 16, 'teach', 'advanced', 'Hatha yoga asanas, breath control, guided meditation, and posture alignment.'),
  (10, 14, 'learn', 'beginner', 'Aperture, shutter speed, ISO exposure triangle, and portrait composition.');

-- ==============================================================
-- 5. Swap Requests
-- 2 Completed, 2 Accepted, 2 Pending
-- ==============================================================
INSERT INTO swap_requests (id, sender_id, receiver_id, skill_wanted_id, skill_offered_id, message, meeting_mode, status, created_at) VALUES
  -- Request 1: Riya & Aman (Completed Swap)
  (1, 1, 2, 5, 1, 'Hey Aman! Saw you play guitar in the college band. Would love to swap Python lessons for acoustic guitar basics!', 'both', 'completed', DATE_SUB(NOW(), INTERVAL 10 DAY)),
  -- Request 2: Pooja & Rahul (Completed Swap)
  (2, 3, 4, 2, 7, 'Hi Rahul! I have Figma UI components ready and want to code them into HTML/CSS. I can mentor you on UI/UX design in return!', 'online', 'completed', DATE_SUB(NOW(), INTERVAL 7 DAY)),
  -- Request 3: Sneha & Vikram (Accepted Swap - Active Study)
  (3, 5, 6, 10, 3, 'Bonjour Vikram! Preparing for student exchange in Paris next semester. I can coach you in DSA algorithms for tech interviews in exchange for French!', 'online', 'accepted', DATE_SUB(NOW(), INTERVAL 3 DAY)),
  -- Request 4: Ananya & Rohan (Accepted Swap)
  (4, 7, 8, 19, 15, 'Hi Rohan! I love video editing and want to improve my stage presentation. Would you like to swap speech prep for Premiere video tips?', 'both', 'accepted', DATE_SUB(NOW(), INTERVAL 2 DAY)),
  -- Request 5: Neha -> Kabir (Pending Request)
  (5, 9, 10, 16, 18, 'Hi Kabir, I would love to learn morning Pranayama yoga from you! I can share digital marketing and Instagram growth tips.', 'online', 'pending', DATE_SUB(NOW(), INTERVAL 1 DAY)),
  -- Request 6: Kabir -> Rohan (Pending Request)
  (6, 10, 8, 19, 16, 'Hello Rohan! I want to prepare a public talk on mindfulness. Happy to teach you yoga relaxation in exchange.', 'in_person', 'pending', DATE_SUB(NOW(), INTERVAL 5 HOUR));

-- ==============================================================
-- 6. Chat Messages (3 Active Accepted Conversations)
-- ==============================================================
-- Conversation 1: Riya & Aman (Request 1)
INSERT INTO messages (id, request_id, sender_id, body, is_read, created_at) VALUES
  (1, 1, 1, 'Hi Aman! Excited to get started. Do you have an acoustic guitar ready?', TRUE, DATE_SUB(NOW(), INTERVAL 10 DAY)),
  (2, 1, 2, 'Hey Riya! Yes, standard dreadnought with light gauge strings. What Python topics should we cover first?', TRUE, DATE_SUB(NOW(), INTERVAL 9 DAY)),
  (3, 1, 1, 'We will start with variables, data types, and simple loops. I prepared a small interactive notebook for you!', TRUE, DATE_SUB(NOW(), INTERVAL 9 DAY)),
  (4, 1, 2, 'Awesome! And I will show you how to form E minor and G major chords without muting the strings.', TRUE, DATE_SUB(NOW(), INTERVAL 8 DAY));

-- Conversation 2: Pooja & Rahul (Request 2)
INSERT INTO messages (id, request_id, sender_id, body, is_read, created_at) VALUES
  (5, 2, 3, 'Hi Rahul! Thanks for accepting. I have a Figma landing page wireframe that I want to turn into Flexbox layout.', TRUE, DATE_SUB(NOW(), INTERVAL 7 DAY)),
  (6, 2, 4, 'Hello Pooja! That sounds perfect. Flexbox is super intuitive once you understand justify-content and align-items.', TRUE, DATE_SUB(NOW(), INTERVAL 6 DAY)),
  (7, 2, 3, 'Can you also explain media queries? I want to make sure it looks great on a mobile screen.', TRUE, DATE_SUB(NOW(), INTERVAL 6 DAY)),
  (8, 2, 4, 'Definitely! We will write mobile-first CSS rules together.', TRUE, DATE_SUB(NOW(), INTERVAL 5 DAY));

-- Conversation 3: Sneha & Vikram (Request 3)
INSERT INTO messages (id, request_id, sender_id, body, is_read, created_at) VALUES
  (9, 3, 5, 'Salut Vikram! Merci for accepting my request. Looking forward to our French session!', TRUE, DATE_SUB(NOW(), INTERVAL 3 DAY)),
  (10, 3, 6, 'De rien Sneha! We will practice greetings, ordering food in a cafe, and asking for directions.', TRUE, DATE_SUB(NOW(), INTERVAL 2 DAY)),
  (11, 3, 5, 'Perfect. I also scheduled an online video call for our session on Saturday. See you then!', FALSE, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ==============================================================
-- 7. Sessions
-- 2 Completed, 1 Upcoming
-- ==============================================================
INSERT INTO sessions (id, request_id, creator_id, scheduled_at, mode, location_or_link, video_room_token, call_started_at, status, confirmed_by_other, completed_by_user1, completed_by_user2, created_at) VALUES
  -- Session 1: Riya & Aman (Completed Online Session with Jitsi video call)
  (1, 1, 1, DATE_SUB(NOW(), INTERVAL 8 DAY), 'online', 'https://meet.jit.si/swapify-a1b2c3d4e5f67890', 'a1b2c3d4e5f67890', DATE_SUB(NOW(), INTERVAL 8 DAY), 'completed', TRUE, TRUE, TRUE, DATE_SUB(NOW(), INTERVAL 9 DAY)),
  -- Session 2: Pooja & Rahul (Completed In-Person Campus Session)
  (2, 2, 3, DATE_SUB(NOW(), INTERVAL 4 DAY), 'in_person', 'College Library - 2nd Floor Study Room 4', NULL, NULL, 'completed', TRUE, TRUE, TRUE, DATE_SUB(NOW(), INTERVAL 6 DAY)),
  -- Session 3: Sneha & Vikram (Upcoming Confirmed Online Session in 2 Days)
  (3, 3, 5, DATE_ADD(NOW(), INTERVAL 2 DAY), 'online', 'Swapify In-Browser Video Call (Jitsi)', 'f9e8d7c6b5a43210', NULL, 'confirmed', TRUE, FALSE, FALSE, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ==============================================================
-- 8. Reviews (Left for Completed Sessions)
-- ==============================================================
INSERT INTO reviews (id, session_id, reviewer_id, reviewee_id, rating, comment, created_at) VALUES
  -- Session 1 Reviews:
  (1, 1, 1, 2, 5, 'Aman is a fantastic guitar tutor! He patiently guided me through finger placements and rhythm strumming. Highly recommended!', DATE_SUB(NOW(), INTERVAL 8 DAY)),
  (2, 1, 2, 1, 5, 'Riya explained Python functions and data structures with such clarity! Loved the practical exercises.', DATE_SUB(NOW(), INTERVAL 8 DAY)),
  -- Session 2 Reviews:
  (3, 2, 3, 4, 5, 'Rahul is an excellent coding mentor. Walked me through CSS Flexbox and media queries step by step!', DATE_SUB(NOW(), INTERVAL 4 DAY)),
  (4, 2, 4, 3, 5, 'Pooja gave me great insights into Figma typography, auto-layout, and color contrast. Amazing swap!', DATE_SUB(NOW(), INTERVAL 4 DAY));

-- ==============================================================
-- 9. Safety Reports (1 Sample Report for Admin Moderation Demo)
-- ==============================================================
INSERT INTO reports (id, reporter_id, reported_user_id, reason, details, status, admin_note, created_at) VALUES
  (1, 7, 8, 'spam', 'Student posted repetitive promotional links for a paid third-party test series in introductory messages.', 'pending', NULL, DATE_SUB(NOW(), INTERVAL 12 HOUR));

-- ==============================================================
-- 10. Notifications (Sample In-App Activity)
-- ==============================================================
INSERT INTO notifications (user_id, type, text, link, is_read, created_at) VALUES
  (1, 'new_review', '⭐ Aman Verma left you a 5-star review: "Riya explained Python functions and data structures with..."', '/profile/1', TRUE, DATE_SUB(NOW(), INTERVAL 8 DAY)),
  (1, 'session_completed', '🎉 Both partners confirmed completion of the swap!', '/sessions?tab=completed', TRUE, DATE_SUB(NOW(), INTERVAL 8 DAY)),
  (2, 'new_review', '⭐ Riya Sharma left you a 5-star review: "Aman is a fantastic guitar tutor! He patiently guided me..."', '/profile/2', TRUE, DATE_SUB(NOW(), INTERVAL 8 DAY)),
  (5, 'session_confirmed', '✅ Vikram Singh confirmed your learning session on Saturday!', '/sessions', FALSE, DATE_SUB(NOW(), INTERVAL 1 DAY)),
  (6, 'new_message', '💬 Sneha Reddy: "Perfect. I also scheduled an online video call for our session on Saturday. See you then!"', '/chat/3', FALSE, DATE_SUB(NOW(), INTERVAL 1 DAY)),
  (10, 'new_request', 'Neha Joshi sent you a skill swap request!', '/requests?tab=received', FALSE, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- Re-enable foreign key checks
SET FOREIGN_KEY_CHECKS = 1;
