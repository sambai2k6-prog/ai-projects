package com.talentflow.agent.feedback;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record FeedbackScores(
        @JsonProperty("communication") BigDecimal communication,
        @JsonProperty("accuracy")      BigDecimal accuracy,
        @JsonProperty("confidence")    BigDecimal confidence,
        @JsonProperty("teamPlayer")    BigDecimal teamPlayer,
        @JsonProperty("overall")       BigDecimal overall,
        @JsonProperty("strengths")     List<String> strengths,
        @JsonProperty("improvements")  List<String> improvements,
        @JsonProperty("keyQuotes")     Map<String, String> keyQuotes
) {}
