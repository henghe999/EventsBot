package com.example.linear.service;

import com.example.linear.entity.ClassRoom;
import com.example.linear.entity.Question;
import com.example.linear.entity.QuestionAnswerKey;
import com.example.linear.entity.QuestionOption;
import com.example.linear.entity.StudentProfile;
import com.example.linear.entity.TeacherProfile;
import com.example.linear.mapper.ClassRoomMapper;
import com.example.linear.mapper.QuestionMapper;
import com.example.linear.mapper.StudentMapper;
import com.example.linear.mapper.UserMapper;
import com.example.linear.security.RoleType;
import com.example.linear.util.PasswordUtil;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;

@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final SystemConfigService systemConfigService;
    private final UserMapper userMapper;
    private final StudentMapper studentMapper;
    private final ClassRoomMapper classRoomMapper;
    private final QuestionMapper questionMapper;
    private final LeaderboardService leaderboardService;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        systemConfigService.seedDefaults();
        seedUsersAndClasses();
        seedQuestions();
    }

    private void seedUsersAndClasses() {
        LocalDateTime now = LocalDateTime.now();
        Long adminId = userMapper.findByUsername("admin")
            .map(user -> user.getId())
            .orElseGet(() -> userMapper.insertUser("admin", PasswordUtil.encode(environment.getRequiredProperty("seed.admin.password")), RoleType.ADMIN.name(), 0, now));
        Long teacherId = userMapper.findByUsername("teacher01")
            .map(user -> user.getId())
            .orElseGet(() -> userMapper.insertUser("teacher01", PasswordUtil.encode(environment.getRequiredProperty("seed.teacher.password")), RoleType.TEACHER.name(), 1, now));
        if (userMapper.findTeacherProfileByUserId(teacherId).isEmpty()) {
            TeacherProfile teacherProfile = new TeacherProfile();
            teacherProfile.setUserId(teacherId);
            teacherProfile.setNickname("线代教师");
            teacherProfile.setRealName("张老师");
            teacherProfile.setEmail("teacher01@example.com");
            teacherProfile.setCreatedAt(now);
            teacherProfile.setUpdatedAt(now);
            userMapper.insertTeacherProfile(teacherProfile);
        }

        Long classId = classRoomMapper.findByCode("LA2026A")
            .map(ClassRoom::getId)
            .orElseGet(() -> {
                ClassRoom classRoom = new ClassRoom();
                classRoom.setClassName("线性代数一班");
                classRoom.setClassCode("LA2026A");
                classRoom.setTeacherId(teacherId);
                classRoom.setStatus(1);
                classRoom.setCreatedAt(now);
                classRoom.setUpdatedAt(now);
                return classRoomMapper.insert(classRoom);
            });

        Long studentId = userMapper.findByUsername("student01")
            .map(user -> user.getId())
            .orElseGet(() -> userMapper.insertUser("student01", PasswordUtil.encode(environment.getRequiredProperty("seed.student.password")), RoleType.STUDENT.name(), 0, now));
        if (studentMapper.findByUserId(studentId).isEmpty()) {
            StudentProfile profile = new StudentProfile();
            profile.setUserId(studentId);
            profile.setClassId(classId);
            profile.setNickname("示例学生");
            profile.setRealName("李同学");
            profile.setEmail("student01@example.com");
            profile.setRating(systemConfigService.getDecimal("rating.initial"));
            profile.setCompletedSessions(0);
            profile.setAvgRawScore(BigDecimal.ZERO);
            profile.setCreatedAt(now);
            profile.setUpdatedAt(now);
            studentMapper.insert(profile);
        }
        int migratedCount = studentMapper.migrateLegacyInitialRating(new BigDecimal("1000.00"), systemConfigService.getDecimal("rating.initial"), now);
        if (migratedCount > 0) {
            leaderboardService.invalidateAllLeaderboards();
        }
    }

    private void seedQuestions() {
        if (!questionMapper.findActiveQuestions().isEmpty()) {
            return;
        }
        Long creatorId = userMapper.findByUsername("teacher01").orElseThrow().getId();
        seedChoice(creatorId, "DET", 2, "-0.8", "设 n 阶矩阵 A 可逆，则 det(A) 必有何性质？",
            List.of(option("A", "det(A) != 0"), option("B", "det(A) = 0"), option("C", "A 为零矩阵"), option("D", "A 不存在")), "A");
        seedChoice(creatorId, "MAT", 2, "-0.6", "矩阵可逆的充分必要条件是？",
            List.of(option("A", "rank(A)=n"), option("B", "A 所有元素都非零"), option("C", "A 是对称矩阵"), option("D", "A 是上三角矩阵")), "A");
        seedChoice(creatorId, "LES", 2, "-0.5", "齐次线性方程组一定至少有几个解？",
            List.of(option("A", "0 个"), option("B", "1 个"), option("C", "有限多个"), option("D", "与系数矩阵无关")), "B");
        seedChoice(creatorId, "VEC", 3, "0.0", "向量组线性无关时，下列哪项成立？",
            List.of(option("A", "存在非零线性组合为 0"), option("B", "只有零系数线性组合为 0"), option("C", "任意两个向量平行"), option("D", "维数一定为 1")), "B");
        seedChoice(creatorId, "EIG", 3, "0.4", "若 λ 是矩阵 A 的特征值，则下列哪项成立？",
            List.of(option("A", "det(A-λI)=0"), option("B", "det(A+λI)=1"), option("C", "A 必可逆"), option("D", "A 必对角化")), "A");
        seedChoice(creatorId, "QUAD", 4, "0.8", "二次型正定的充要条件之一是？",
            List.of(option("A", "任意主子式都小于 0"), option("B", "顺序主子式全为正"), option("C", "只有一个特征值"), option("D", "矩阵元素全正")), "B");
        seedNumberBlank(creatorId, "DET", 1, "-1.2", "二阶单位矩阵的行列式为多少？", "1");
        seedNumberBlank(creatorId, "MAT", 1, "-1.0", "零矩阵的秩为多少？", "0");
        seedNumberBlank(creatorId, "LES", 3, "0.2", "n 个未知量 n 个方程且系数矩阵可逆时，解的个数为多少？", "1");
        seedExactBlank(creatorId, "VEC", 3, "0.3", "向量空间一组极大线性无关组称为该空间的一组什么？", "基");
        seedExactBlank(creatorId, "EIG", 4, "0.9", "矩阵可相似对角化时，其特征向量应构成一组什么？", "基");
        seedNumberBlank(creatorId, "QUAD", 4, "1.1", "二次型标准形中正平方项个数称为其正什么？", "惯性指数");

        seedChoice(creatorId, "DET", 2, "-0.7", "交换行列式两行后，行列式如何变化？",
            List.of(option("A", "不变"), option("B", "变为相反数"), option("C", "变为平方"), option("D", "变为 0")), "B");
        seedChoice(creatorId, "MAT", 3, "0.1", "初等行变换不会改变矩阵的哪项？",
            List.of(option("A", "秩"), option("B", "所有元素"), option("C", "维数"), option("D", "转置")), "A");
        seedChoice(creatorId, "LES", 3, "0.0", "非齐次线性方程组有解时，其通解通常写成？",
            List.of(option("A", "任一特解加齐次通解"), option("B", "两个特解之差"), option("C", "零解"), option("D", "只与常数项有关")), "A");
        seedChoice(creatorId, "VEC", 2, "-0.2", "下列哪项可作为维数的定义？",
            List.of(option("A", "基中向量个数"), option("B", "向量长度"), option("C", "矩阵行数"), option("D", "矩阵列数")), "A");
        seedChoice(creatorId, "EIG", 4, "0.7", "不同特征值对应的特征向量之间通常满足什么关系？",
            List.of(option("A", "线性无关"), option("B", "相等"), option("C", "必平行"), option("D", "必正交")), "A");
        seedChoice(creatorId, "QUAD", 4, "1.0", "实对称矩阵所对应二次型可通过哪类变换化为标准形？",
            List.of(option("A", "合同变换"), option("B", "相似变换"), option("C", "行变换"), option("D", "列变换")), "A");

        seedExactBlank(creatorId, "DET", 2, "-0.4", "上三角矩阵的行列式等于什么？", "主对角线元素乘积");
        seedExactBlank(creatorId, "MAT", 3, "0.2", "矩阵 AB=I 且 BA=I 时，称 A 与 B 互为什么？", "逆矩阵");
        seedExactBlank(creatorId, "LES", 3, "0.4", "齐次方程组基础解系中向量个数等于解空间的什么？", "维数");
        seedVectorBlank(creatorId, "VEC", 4, "0.9", "二维标准基可写成什么？", "[1,0];[0,1]");
        seedExactBlank(creatorId, "EIG", 5, "1.3", "矩阵特征多项式的根就是矩阵的什么？", "特征值");
        seedExactBlank(creatorId, "QUAD", 5, "1.4", "二次型中负平方项个数称为其负什么？", "惯性指数");
    }

    private void seedChoice(Long creatorId, String chapter, int level, String theta, String stem, List<QuestionOption> options, String answer) {
        Question question = baseQuestion(creatorId, chapter, "CHOICE", level, theta, stem);
        Long questionId = questionMapper.insertQuestion(question);
        questionMapper.insertOptions(questionId, options);
        QuestionAnswerKey answerKey = new QuestionAnswerKey();
        answerKey.setAnswerValue(answer);
        answerKey.setAnswerType("EXACT");
        answerKey.setIsPrimary(1);
        questionMapper.insertAnswerKeys(questionId, List.of(answerKey));
    }

    private void seedNumberBlank(Long creatorId, String chapter, int level, String theta, String stem, String answer) {
        Question question = baseQuestion(creatorId, chapter, "BLANK", level, theta, stem);
        Long questionId = questionMapper.insertQuestion(question);
        QuestionAnswerKey answerKey = new QuestionAnswerKey();
        answerKey.setAnswerValue(answer);
        answerKey.setAnswerType("NUMBER");
        answerKey.setTolerance(new BigDecimal("0.001"));
        answerKey.setIsPrimary(1);
        questionMapper.insertAnswerKeys(questionId, List.of(answerKey));
    }

    private void seedExactBlank(Long creatorId, String chapter, int level, String theta, String stem, String answer) {
        Question question = baseQuestion(creatorId, chapter, "BLANK", level, theta, stem);
        Long questionId = questionMapper.insertQuestion(question);
        QuestionAnswerKey answerKey = new QuestionAnswerKey();
        answerKey.setAnswerValue(answer);
        answerKey.setAnswerType("EXACT");
        answerKey.setIsPrimary(1);
        questionMapper.insertAnswerKeys(questionId, List.of(answerKey));
    }

    private void seedVectorBlank(Long creatorId, String chapter, int level, String theta, String stem, String answers) {
        Question question = baseQuestion(creatorId, chapter, "BLANK", level, theta, stem);
        Long questionId = questionMapper.insertQuestion(question);
        List<QuestionAnswerKey> answerKeys = new ArrayList<>();
        String[] parts = answers.split(";");
        for (int index = 0; index < parts.length; index++) {
            QuestionAnswerKey answerKey = new QuestionAnswerKey();
            answerKey.setAnswerValue(parts[index]);
            answerKey.setAnswerType("VECTOR");
            answerKey.setIsPrimary(index == 0 ? 1 : 0);
            answerKeys.add(answerKey);
        }
        questionMapper.insertAnswerKeys(questionId, answerKeys);
    }

    private Question baseQuestion(Long creatorId, String chapter, String type, int level, String theta, String stem) {
        LocalDateTime now = LocalDateTime.now();
        Question question = new Question();
        question.setQuestionType(type);
        question.setChapterCode(chapter);
        question.setStem(stem);
        question.setDifficultyLevel(level);
        question.setDifficultyTheta(new BigDecimal(theta));
        question.setDifficultyWeight(defaultWeight(level));
        question.setStatus(1);
        question.setCreatedBy(creatorId);
        question.setCreatedAt(now);
        question.setUpdatedAt(now);
        return question;
    }

    private QuestionOption option(String key, String text) {
        QuestionOption option = new QuestionOption();
        option.setOptionKey(key);
        option.setOptionText(text);
        option.setSortOrder(key.charAt(0) - 'A' + 1);
        return option;
    }

    private BigDecimal defaultWeight(int level) {
        return switch (level) {
            case 1 -> new BigDecimal("0.80");
            case 2 -> new BigDecimal("0.95");
            case 3 -> new BigDecimal("1.10");
            case 4 -> new BigDecimal("1.25");
            default -> new BigDecimal("1.40");
        };
    }
}
