package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.Common.CommonUtil;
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

    @Tool(name = "searchByInternet", value =
          "联网搜索引擎（Tavily），用于获取模型训练数据之外的实时或最新信息。" +
          "何时调用：(1) 用户明确要求'搜索/查一下/联网'；(2) 问题涉及最新事件、新闻、价格、版本号、人物动态等时效性内容；(3) 你自身不确定的事实性问题。" +
          "何时不调用：(1) 通用常识、历史、科学原理等稳定知识；(2) 用户问的是其上传文档或会话文件内容（用对应检索工具）；(3) 简单计算或闲聊。" +
          "参数 query：精炼的搜索关键词或自然语言问句（中英文均可）。" +
          "返回：JSON 格式的搜索结果（含标题、链接、摘要），最多 3 条。" +
          "失败处理：若返回为空或异常，告知用户'联网搜索失败'并尝试简化 query 重试一次。")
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

    @Tool("查询指定城市或区县的当前天气（温度、湿度、天气状况）。" +
          "何时调用：用户问'XX 天气怎么样/冷不冷/要带伞吗'等当前天气问题时。" +
          "何时不调用：(1) 历史天气或气候统计（本工具不支持）；(2) 用户问未来多日天气预报（仅支持当天）；(3) 用户只是比喻（如'今天天气真好'闲聊）。" +
          "参数 location：必须是城市/区县的拼音全拼，如 'Beijing'、'Xinyang'、'Shanghai'。切勿传中文！多词用空格分隔，如 'New York'。" +
          "返回：中文格式的天气描述；查询失败返回 '查询失败：原因'。" +
          "失败处理：若返回失败，告知用户并建议改用更标准的城市英文名重试。")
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

            return CommonUtil.parseWeatherResponse(body);

        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    @Tool("获取当前时间，返回前端时钟 UI 渲染标签。" +
          "何时调用：用户问'现在几点/今天日期/现在是什么时候'等当前时间问题时。" +
          "何时不调用：(1) 用户问历史时间或未来时间；(2) 用户问的是时长/时差计算；(3) 闲聊中提到时间但不需要精确回答。" +
          "参数 location：地点英文名，如 'Beijing, China'。不指定时传空字符串或省略，默认北京时间。" +
          "返回：形如 [UI:Clock:时间戳|地点] 的标签，你必须在回复中原样输出此标签（含中括号），不要额外解释。" +
          "失败处理：本工具一般不会失败；如返回异常，直接告知用户当前无法获取时间。")
    public String getNowTime(@P("查询时间的地点，如果不指定则默认为 Beijing, China") String location) {
        if (location == null || location.trim().isEmpty()) {
            location = "Beijing, China";
        }
        String time = java.time.ZonedDateTime.now().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        return String.format("请严格在回复中输出此标签（包含中括号）：[UI:Clock:%s|%s]", time, location);
    }
}
