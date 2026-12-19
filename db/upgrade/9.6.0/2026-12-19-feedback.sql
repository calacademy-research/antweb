-- Feedback on the search and tool pages (Brian Fisher, 2026-12-19): one row an answer given with the Feedback button
-- (common/feedbackButton.jsp, FeedbackAction).
--
--   feedback   key id
--     id         auto
--     created    when (the server's time)
--     verdict    yes or no (was the page useful)
--     comment    the person's words, up to 2000 characters, may be empty
--     email      for a reply, may be empty
--     page       the path of the page (no query, no host)
--     login_id   login.id when signed in, else 0
--
-- The application creates the table when it is missing (Feedback.ensureSchema); this file records it and can be run
-- by hand (safe to run twice). Undo: drop table feedback;

CREATE TABLE IF NOT EXISTS feedback (
  id int NOT NULL AUTO_INCREMENT PRIMARY KEY,
  created datetime NOT NULL,
  verdict varchar(3) NOT NULL,
  comment varchar(2000) NOT NULL,
  email varchar(200) NOT NULL,
  page varchar(300) NOT NULL,
  login_id int NOT NULL DEFAULT 0,
  KEY (created)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
