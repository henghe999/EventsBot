-- High-intensity verification queries.
-- Run this against linear_algebra_test after k6/Playwright/JUnit execution.
-- Expected: anomaly result sets should be empty, and count checks should match the run scale.

SET NAMES utf8;
SET @student_prefix := 'perf_student_%';

SELECT 'quiz_sessions_by_status' AS check_name, qs.status, COUNT(*) AS row_count
FROM quiz_sessions qs
JOIN users u ON u.id = qs.student_id
WHERE u.username LIKE @student_prefix
GROUP BY qs.status;

SELECT 'answer_records_total' AS check_name, COUNT(*) AS row_count
FROM answer_records ar
JOIN users u ON u.id = ar.student_id
WHERE u.username LIKE @student_prefix;

SELECT 'rating_history_total' AS check_name, COUNT(*) AS row_count
FROM rating_history rh
JOIN users u ON u.id = rh.student_id
WHERE u.username LIKE @student_prefix;

SELECT 'completed_sessions_without_rating_history' AS anomaly, qs.id AS session_id, u.username
FROM quiz_sessions qs
JOIN users u ON u.id = qs.student_id
LEFT JOIN rating_history rh ON rh.session_id = qs.id
WHERE u.username LIKE @student_prefix
  AND qs.status = 'COMPLETED'
  AND rh.id IS NULL;

SELECT 'multiple_rating_history_per_session' AS anomaly, session_id, COUNT(*) AS row_count
FROM rating_history
WHERE session_id IS NOT NULL
GROUP BY session_id
HAVING COUNT(*) > 1;

SELECT 'duplicate_session_item_no' AS anomaly, session_id, item_no, COUNT(*) AS row_count
FROM quiz_session_items
GROUP BY session_id, item_no
HAVING COUNT(*) > 1;

SELECT 'duplicate_answer_record' AS anomaly, session_item_id, COUNT(*) AS row_count
FROM answer_records
GROUP BY session_item_id
HAVING COUNT(*) > 1;

SELECT 'rating_out_of_range' AS anomaly, u.username, sp.rating
FROM student_profiles sp
JOIN users u ON u.id = sp.user_id
WHERE u.username LIKE @student_prefix
  AND (sp.rating < 0 OR sp.rating > 3000);

SELECT 'student_without_class' AS anomaly, u.username
FROM student_profiles sp
JOIN users u ON u.id = sp.user_id
WHERE u.username LIKE @student_prefix
  AND sp.class_id IS NULL;

SELECT 'top_20_global_leaderboard_sample' AS check_name,
       u.username,
       sp.rating,
       sp.avg_raw_score,
       sp.completed_sessions
FROM student_profiles sp
JOIN users u ON u.id = sp.user_id
WHERE u.role = 'STUDENT'
ORDER BY sp.rating DESC, sp.avg_raw_score DESC, u.id ASC
LIMIT 20;
