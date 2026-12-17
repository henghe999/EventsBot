#!/usr/bin/env node

const args = new Map();
for (let index = 2; index < process.argv.length; index += 2) {
  args.set(process.argv[index], process.argv[index + 1]);
}

const studentCount = Number(args.get('--students') || 600);
const questionCount = Number(args.get('--questions') || 2000);
const chapters = ['DET', 'MAT', 'LES', 'VEC', 'EIG', 'QUAD'];

function sql(value) {
  return String(value).replaceAll("\\", "\\\\").replaceAll("'", "''");
}

function weight(level) {
  return [0, 0.8, 0.95, 1.1, 1.25, 1.4][level] || 1.1;
}

function theta(level, index) {
  const base = [-1.6, -0.8, 0.0, 0.8, 1.6][level - 1] || 0;
  const jitter = ((index % 7) - 3) * 0.035;
  return (base + jitter).toFixed(3);
}

console.log('-- Generated high-intensity test dataset. Import into linear_algebra_test only.');
console.log('SET NAMES utf8;');
console.log("SET @teacher_id := (SELECT id FROM users WHERE username = 'teacher01' LIMIT 1);");
console.log("SET @class_id := (SELECT id FROM classes WHERE class_code = 'LA2026A' LIMIT 1);");
console.log("SET @student_password_hash := (SELECT password_hash FROM users WHERE username = 'student01' LIMIT 1);");
console.log("DELETE ar FROM answer_records ar JOIN users u ON u.id = ar.student_id WHERE u.username LIKE 'perf_student_%';");
console.log("DELETE rh FROM rating_history rh JOIN users u ON u.id = rh.student_id WHERE u.username LIKE 'perf_student_%';");
console.log("DELETE qsi FROM quiz_session_items qsi JOIN quiz_sessions qs ON qs.id = qsi.session_id JOIN users u ON u.id = qs.student_id WHERE u.username LIKE 'perf_student_%';");
console.log("DELETE qs FROM quiz_sessions qs JOIN users u ON u.id = qs.student_id WHERE u.username LIKE 'perf_student_%';");
console.log("DELETE sp FROM student_profiles sp JOIN users u ON u.id = sp.user_id WHERE u.username LIKE 'perf_student_%';");
console.log("DELETE FROM users WHERE username LIKE 'perf_student_%';");
console.log("DELETE ak FROM question_answer_keys ak JOIN questions q ON q.id = ak.question_id WHERE q.stem LIKE 'PERF-Q-%';");
console.log("DELETE qo FROM question_options qo JOIN questions q ON q.id = qo.question_id WHERE q.stem LIKE 'PERF-Q-%';");
console.log("DELETE FROM questions WHERE stem LIKE 'PERF-Q-%';");

for (let index = 1; index <= studentCount; index += 1) {
  const suffix = String(index).padStart(4, '0');
  const username = `perf_student_${suffix}`;
  console.log(`INSERT INTO users(username, password_hash, role, status, must_change_password, created_at, updated_at) VALUES('${username}', @student_password_hash, 'STUDENT', 1, 0, NOW(), NOW());`);
  console.log(`INSERT INTO student_profiles(user_id, class_id, nickname, real_name, email, rating, completed_sessions, avg_raw_score, created_at, updated_at) SELECT id, @class_id, 'Perf Student ${suffix}', 'Perf Student ${suffix}', '${username}@example.com', 0, 0, 0, NOW(), NOW() FROM users WHERE username='${username}';`);
}

for (let index = 1; index <= questionCount; index += 1) {
  const isChoice = index <= Math.floor(questionCount * 0.6);
  const chapter = chapters[index % chapters.length];
  const level = ((index - 1) % 5) + 1;
  const id = String(index).padStart(5, '0');
  const stem = `PERF-Q-${id} ${chapter} Level ${level} ${isChoice ? 'Choice' : 'Blank'} Test Question`;
  console.log(`INSERT INTO questions(question_type, chapter_code, stem, difficulty_level, difficulty_theta, difficulty_weight, status, created_by, import_batch_id, created_at, updated_at) VALUES('${isChoice ? 'CHOICE' : 'BLANK'}', '${chapter}', '${sql(stem)}', ${level}, ${theta(level, index)}, ${weight(level).toFixed(3)}, 1, @teacher_id, NULL, NOW(), NOW());`);
  console.log('SET @question_id := LAST_INSERT_ID();');
  if (isChoice) {
    console.log("INSERT INTO question_options(question_id, option_key, option_text, sort_order) VALUES(@question_id, 'A', 'Correct Answer', 1), (@question_id, 'B', 'Distractor One', 2), (@question_id, 'C', 'Distractor Two', 3), (@question_id, 'D', 'Distractor Three', 4);");
    console.log("INSERT INTO question_answer_keys(question_id, answer_value, answer_type, tolerance, is_primary) VALUES(@question_id, 'A', 'EXACT', NULL, 1);");
  } else {
    console.log("INSERT INTO question_answer_keys(question_id, answer_value, answer_type, tolerance, is_primary) VALUES(@question_id, '1', 'NUMBER', 0.0010, 1), (@question_id, '1.0', 'NUMBER', 0.0010, 0);");
  }
}

console.log('DELETE FROM system_configs WHERE config_key IN (\'rating.initial\', \'rating.min\', \'rating.max\');');
console.log("INSERT INTO system_configs(config_key, config_value, description, updated_by, updated_at) VALUES('rating.initial', '0', 'Initial student rating.', 1, NOW()), ('rating.min', '0', 'Minimum student rating.', 1, NOW()), ('rating.max', '3000', 'Maximum student rating.', 1, NOW());");
