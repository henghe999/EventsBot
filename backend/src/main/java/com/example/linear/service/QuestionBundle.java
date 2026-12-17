package com.example.linear.service;

import com.example.linear.entity.Question;
import com.example.linear.entity.QuestionAnswerKey;
import com.example.linear.entity.QuestionOption;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class QuestionBundle {
    private Question question;
    private List<QuestionOption> options;
    private List<QuestionAnswerKey> answerKeys;
}
