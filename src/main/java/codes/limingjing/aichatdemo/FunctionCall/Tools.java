package codes.limingjing.aichatdemo.FunctionCall;

import codes.limingjing.aichatdemo.Mapper.BookMapper;
import codes.limingjing.aichatdemo.Pojo.Book;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Pojo.Memo;
import codes.limingjing.aichatdemo.Query.bookQuery;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;


@Slf4j
public class Tools {


    //邮箱配置
    @Value("${qqemail.smtp.host}")
    private String SMTP_HOST;
    @Value("${qqemail.smtp.port}")
    private String SMTP_PORT;
    @Value("${qqemail.from.email}")
    private String FROM_EMAIL;
    @Value("${qqemail.auth.code}")
    private String AUTH_CODE;



    @Value("${tavily.api-key}")
    private String apiKey;

    @Autowired
    private BookMapper bookMapper;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ChatSessionService  chatSessionService;

    @Tool(name = "multiply", value = "用于乘法计算的工具（注意此方法的方法的返回值是int类型，注意防止计算结果溢出，如果计算数值过大，可以放弃此工具，返回提示：结果过大无法计算的提示）")
    public int multiply(int a, int b) {
        return a * b;
    }


    @Tool(name = "queryBookByStatus")
    public List<Book> queryBookByStatus(bookQuery query) {
        List<Book> books = bookMapper.selectBookByStatus(query.getStatus());
        System.out.println(books);
        return books;
    }

    @Tool(name = "searchByInternet",value = "联网搜索工具")
    public String searchByInternet(@P("搜索信息") String query){
        String url = "https://api.tavily.com/search";
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = new HashMap<>();
        body.put("api_key", apiKey);
        System.out.println("秘钥："+apiKey);
        body.put("query", query);
        body.put("max_results", 3);
        HttpEntity<Map<String, Object>> httpEntity = new HttpEntity<>(body, httpHeaders);
        return  restTemplate.postForObject(url, httpEntity, String.class);
    }


    @Tool(name = "sendEmail",value = "用于发邮件的工具")
    public String sendEmail(
            @P("收件人邮箱地址") String toEmail,
            @P("邮件主题") String subject,
            @P("邮件正文内容") String content) {
        Properties props = new Properties();
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", SMTP_PORT);
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", "true");
        props.put("mail.smtp.socketFactory.class", "jakarta.net.ssl.SSLSocketFactory");
        Authenticator authenticator = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(FROM_EMAIL, AUTH_CODE);
            }
        };

        Session session = Session.getInstance(props, authenticator);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(FROM_EMAIL));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            message.setSubject(subject);
            message.setText(content);
            message.setSentDate(new java.util.Date());

            Transport.send(message);
            return "邮件发送成功！\n收件人：" + toEmail + "\n主题：" + subject;

        } catch (MessagingException e) {
            return "发送失败：" + e.getMessage();
        }
    }

    @Value("${weather.api-key}")
    private String WEATHER_API_KEY;

    private static final ObjectMapper mapper = new ObjectMapper();

    @Tool("查询指定城市或区县的当前天气")
    public String getWeather(@P("城市名称或区县名称，如：北京、杭州、余杭区") String location) {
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

            // 调试：打印原始返回，便于排查字段名问题
            System.out.println("=== WeatherAPI 原始返回 ===");
            System.out.println(body);
            System.out.println("===========================");

            // 检查是否有错误
            if (body.contains("\"error\"")) {
                JsonNode errorNode = mapper.readTree(body).get("error");
                String errorMsg = errorNode.get("message").asText();
                return "查询失败：" + errorMsg;
            }

            return parseWeatherResponse(body);

        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    /**
     * 1. 记笔记工具
     * 当大模型觉得用户说的话很重要（比如用户的个人信息、喜好、约定等），
     * 大模型会自动调用这个工具，把事实写进 MongoDB。
     */
    @Tool("把用户的关键事实、个人信息或喜好保存到长期记忆（备忘录）中")
    public String saveMemory(@ToolMemoryId String sessionId,
                             @P("提取出需要记住的、精炼的核心事实。例如：'用户的妻子叫小红'") String fact) {
        //通过会话id获取用户信息
        ChatSession session = chatSessionService.getById(sessionId);
        String username = session.getUserName();


        Memo memo = new Memo();
        memo.setUserName(username);
        memo.setFact(fact);
        memo.setCreateTime(new Date());

        mongoTemplate.save(memo);

        return "记忆已成功保存至长期备忘录";
    }


    /**
     * 2. 查笔记工具
     * 当大模型回答问题前，如果发现需要提取之前记住的信息，
     * 它会自动调用这个工具，去 MongoDB 里进行正则模糊搜索。
     */
    @Tool("从长期记忆（备忘录）中搜索之前保存过的用户个人信息或事实")
    public String searchMemory(@ToolMemoryId String sessionId,
                               @P("要搜索的核心关键词") String keyword) {

        //通过会话id获取用户信息
        ChatSession session = chatSessionService.getById(sessionId);
        String username = session.getUserName();


        Query query = new Query();
        // 搜索属于该用户，并且事实内容中包含这个 keyword 的记录（忽略大小写）
        query.addCriteria(Criteria.where("userName").is(username)
                .and("fact").regex(keyword, "i"));

        List<Memo> memos = mongoTemplate.find(query, Memo.class);

        if (memos.isEmpty()) {
            return "长期记忆中没有找到与该关键词相关的信息";
        }

        StringBuilder result = new StringBuilder("从长期记忆中找到了以下相关事实：\n");
        for (Memo memo : memos) {
            result.append("- ").append(memo.getFact()).append("\n");
        }
        return result.toString();
    }

    private String parseWeatherResponse(String json) throws Exception {
        JsonNode root = mapper.readTree(json);

        // 检查 root 下有哪些字段
        System.out.println("root 字段列表：");
        root.fieldNames().forEachRemaining(System.out::println);

        // 安全获取字段，加 null 检查
        JsonNode location = root.get("location");
        JsonNode current = root.get("current");

        if (location == null || current == null) {
            throw new Exception("返回数据缺少 location 或 current 节点");
        }

        JsonNode condition = current.get("condition");
        if (condition == null) {
            throw new Exception("返回数据缺少 condition 节点");
        }
        // 安全获取文本字段
        String name = safeGetText(location, "name");
        String region = safeGetText(location, "region");
        String country = safeGetText(location, "country");
        String text = safeGetText(condition, "text");
        String tempC = safeGetText(current, "temp_c");
        String feelsLikeC = safeGetText(current, "feelslike_c");
        String humidity = safeGetText(current, "humidity");
        String windKph = safeGetText(current, "wind_kph");
        String windScale = safeGetText(current, "wind_scale");
        String visKm = safeGetText(current, "vis_km");
        String pressureMb = safeGetText(current, "pressure_mb");
        String uv = safeGetText(current, "uv");
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" (").append(region).append(", ").append(country).append(")\n");
        sb.append("天气状况：").append(text).append("\n");
        sb.append("温度：").append(tempC).append("°C（体感 ").append(feelsLikeC).append("°C）\n");
        sb.append("湿度：").append(humidity).append("%\n");
        sb.append("风速：").append(windKph).append(" km/h（").append(windScale).append("级）\n");
        sb.append("能见度：").append(visKm).append(" km\n");
        sb.append("气压：").append(pressureMb).append(" mb\n");
        sb.append("紫外线指数：").append(uv);
        return sb.toString();
    }

    // 安全获取文本字段，避免 NPE
    private String safeGetText(JsonNode node, String fieldName) {
        JsonNode field = node.get(fieldName);
        if (field == null) {
            System.out.println("警告：字段 [" + fieldName + "] 不存在或为 null");
            return "未知";
        }
        return field.asText();
    }



    @Tool("获取当前时间")
    public String getNowTime(){
        return LocalDateTime.now().toString();
    }








}
