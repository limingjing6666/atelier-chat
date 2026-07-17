package codes.limingjing.aichatdemo.FunctionCall;

import codes.limingjing.aichatdemo.Common.commonUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 联网类工具:联网搜索 / 天气查询 / 当前时间。
 */
@Slf4j
@Component("internetTools")
public class InternetTools {

    @Value("${tavily.api-key}")
    private String apiKey;

    @Value("${weather.api-key}")
    private String WEATHER_API_KEY;

    @Autowired
    private RestTemplate restTemplate;


    private static final ObjectMapper mapper = new ObjectMapper();

    @Tool(name = "searchByInternet", value = "联网搜索工具")
    public String searchByInternet(@P("搜索信息") String query) {
        String url = "https://api.tavily.com/search";
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = new HashMap<>();
        body.put("api_key", apiKey);
        body.put("query", query);
        body.put("max_results", 3);
        HttpEntity<Map<String, Object>> httpEntity = new HttpEntity<>(body, httpHeaders);
        return restTemplate.postForObject(url, httpEntity, String.class);
    }

    @Tool("查询指定城市或区县的当前天气")
    public String getWeather(@P("城市或区县名称的拼音（必须全拼！）。比如查询信阳传 Xinyang，查询北京传 Beijing，切勿传中文！") String location) {
        try {
            String url = "https://api.weatherapi.com/v1/current.json"
                    + "?key=" + WEATHER_API_KEY
                    + "&q=" + URLEncoder.encode(location, StandardCharsets.UTF_8)
                    + "&lang=zh";

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());

            String body = response.body();

            if (body.contains("\"error\"")) {
                JsonNode errorNode = mapper.readTree(body).get("error");
                String errorMsg = errorNode.get("message").asText();
                return "查询失败：" + errorMsg;
            }

            return commonUtil.parseWeatherResponse(body);

        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    @Tool("获取当前时间。当你需要回复用户当前时间时，你必须在回复中原样输出工具返回的特殊标记，不需要额外解释。")
    public String getNowTime(@P("查询时间的地点，如果不指定则默认为 Beijing, China") String location) {
        if (location == null || location.trim().isEmpty()) {
            location = "Beijing, China";
        }
        String time = java.time.ZonedDateTime.now().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        return String.format("请严格在回复中输出此标签（包含中括号）：[UI:Clock:%s|%s]", time, location);
    }
}
