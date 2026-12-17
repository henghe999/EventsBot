package com.example.linear;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_HIGH_INTENSITY_TESTS", matches = "true")
class HighIntensityApiContractTests {

    private static final String PREFIX = "hit_api_";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("""
            DELETE ar FROM answer_records ar
            JOIN users u ON u.id = ar.student_id
            WHERE u.username LIKE ?
            """, PREFIX + "%");
        jdbcTemplate.update("""
            DELETE rh FROM rating_history rh
            JOIN users u ON u.id = rh.student_id
            WHERE u.username LIKE ?
            """, PREFIX + "%");
        jdbcTemplate.update("""
            DELETE qsi FROM quiz_session_items qsi
            JOIN quiz_sessions qs ON qs.id = qsi.session_id
            JOIN users u ON u.id = qs.student_id
            WHERE u.username LIKE ?
            """, PREFIX + "%");
        jdbcTemplate.update("""
            DELETE qs FROM quiz_sessions qs
            JOIN users u ON u.id = qs.student_id
            WHERE u.username LIKE ?
            """, PREFIX + "%");
        jdbcTemplate.update("""
            DELETE sp FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE u.username LIKE ?
            """, PREFIX + "%");
        jdbcTemplate.update("DELETE FROM users WHERE username LIKE ?", PREFIX + "%");
    }

    @Test
    void studentCanRegisterLoginStartAndCannotFinishEmptySession() throws Exception {
        String username = PREFIX + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        String registerJson = """
            {"username":"%s","password":"Qa123456","nickname":"High Intensity API","classCode":"LA2026A"}
            """.formatted(username);

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType("application/json")
                .content(registerJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.initialRating").value(0));

        String token = login(username, "Qa123456");

        String startBody = mockMvc.perform(post("/api/v1/quiz/start")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.sessionId").exists())
            .andExpect(jsonPath("$.data.itemNo").value(1))
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);

        JsonNode data = objectMapper.readTree(startBody).get("data");
        long sessionId = data.get("sessionId").asLong();
        int itemNo = data.get("itemNo").asInt();

        mockMvc.perform(post("/api/v1/quiz/sessions/" + sessionId + "/finish")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(42201));

        jdbcTemplate.update("""
            UPDATE quiz_session_items
            SET served_at = DATE_SUB(NOW(), INTERVAL 90 SECOND)
            WHERE session_id = ? AND item_no = ?
            """, sessionId, itemNo);

        String currentBody = mockMvc.perform(get("/api/v1/quiz/sessions/" + sessionId + "/current")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        assertThat(objectMapper.readTree(currentBody).get("data").get("elapsedSeconds").asInt()).isGreaterThanOrEqualTo(80);

        String submitBody = """
            {"itemNo":%d,"answer":"A","clientSubmitAt":"2026-06-07T00:00:00Z"}
            """.formatted(itemNo);
        mockMvc.perform(post("/api/v1/quiz/sessions/" + sessionId + "/answers")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(submitBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.itemNo").value(itemNo));

        mockMvc.perform(post("/api/v1/quiz/sessions/" + sessionId + "/answers")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(submitBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(40901));

        mockMvc.perform(post("/api/v1/quiz/sessions/" + sessionId + "/finish")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.summary.status").value("COMPLETED"))
            .andExpect(jsonPath("$.data.summary.answeredItems").value(1))
            .andExpect(jsonPath("$.data.summary.finishType").value("EARLY_EXIT"))
            .andExpect(jsonPath("$.data.summary.ratingAfter").exists());

        mockMvc.perform(get("/api/v1/leaderboard/global?pageNo=1&pageSize=20")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.records").isArray());
    }

    private String login(String username, String password) throws Exception {
        String loginBody = """
            {"username":"%s","password":"%s"}
            """.formatted(username, password);
        String response = mockMvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(loginBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.accessToken").exists())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(response).get("data").get("accessToken").asText();
    }
}
