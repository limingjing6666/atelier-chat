package codes.limingjing.aichatdemo.FunctionCall;

import codes.limingjing.aichatdemo.Common.commonUtil;
import codes.limingjing.aichatdemo.Pojo.*;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import codes.limingjing.aichatdemo.Service.GitHubService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vladsch.flexmark.docx.converter.DocxRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;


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
    private RestTemplate restTemplate;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ChatSessionService  chatSessionService;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("knowledgeStore")
    private EmbeddingStore<TextSegment> knowledgeStore;

    @Autowired
    private GitHubService gitHubService;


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

            return commonUtil.parseWeatherResponse(body);

        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    /**
     * 记忆管理工具（Hermes 范式）
     * 统一处理 add, replace, remove 操作，带有字符上限检测，强制AI自己做合并压缩。
     */
    @Tool("管理用户的profile和memory。当你听到用户透露新的个人喜好、项目背景或要求你记住某事时，必须主动调用此工具保存。如果超过字数上限，会返回错误，你需要用 replace 去精简记忆。")
    public String memory(@ToolMemoryId String sessionId,
                         @P("操作类型：'add'(新增), 'replace'(替换), 'remove'(删除)") String action,
                         @P("保存目标：'user'(用户个人档案/画像) 或 'memory'(项目/环境背景备忘录)") String target,
                         @P("要保存或更新的具体内容，必须精炼") String content,
                         @P("仅在 replace 或 remove 时需要提供，必须是旧内容中的一段能唯一匹配的子串") String oldText) {

        ChatSession session = chatSessionService.getById(sessionId);
        String username = session.getUserName();

        if ("user".equalsIgnoreCase(target)) {
            // 操作 UserProfile
            UserProfile profile = mongoTemplate.findById(username, UserProfile.class);
            if (profile == null) {
                profile = new UserProfile(username, "", new Date());
            }
            String summary = profile.getSummary() != null ? profile.getSummary() : "";

            if ("add".equalsIgnoreCase(action)) {
                String newSummary = summary + (summary.isEmpty() ? "" : "§") + content;
                if (newSummary.length() > 500) {
                    return "错误：当前 user 档案超过 500 字符限制 (当前 " + newSummary.length() + "/500)。请使用 'replace' 操作精简、合并当前信息。当前内容: " + summary;
                }
                profile.setSummary(newSummary);
                profile.setUpdateTime(new Date());
                mongoTemplate.save(profile);
                return "用户画像 (user) 新增成功。";
            } else if ("replace".equalsIgnoreCase(action) || "remove".equalsIgnoreCase(action)) {
                if (oldText == null || oldText.isBlank() || !summary.contains(oldText)) {
                    return "错误：旧文本 (oldText) 未在记忆中找到。当前内容: " + summary;
                }
                // 这里用简单的子串替换
                String newSummary;
                if ("replace".equalsIgnoreCase(action)) {
                    newSummary = summary.replace(oldText, content);
                } else {
                    newSummary = summary.replace(oldText, "");
                }
                // 清理可能遗留的冗余分隔符
                newSummary = newSummary.replace("§§", "§").replaceAll("^§|§$", "");

                if (newSummary.length() > 500) {
                    return "错误：替换后仍然超过 500 字符限制 (当前 " + newSummary.length() + "/500)。请进一步压缩。当前内容: " + summary;
                }
                profile.setSummary(newSummary);
                profile.setUpdateTime(new Date());
                mongoTemplate.save(profile);
                return "用户画像 (user) " + action + " 成功。";
            } else {
                return "未知操作类型 action: " + action;
            }

        } else if ("memory".equalsIgnoreCase(target)) {
            // 操作 Memo
            if ("add".equalsIgnoreCase(action)) {
                // 检查总字数是否超限，超限时自动淘汰最旧条目
                List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(username)), Memo.class);
                int totalLen = memos.stream().mapToInt(m -> m.getFact().length()).sum() + content.length();
                if (totalLen > 1000) {
                    // 按时间升序排列，淘汰最旧的条目
                    memos.sort(Comparator.comparing(Memo::getCreateTime));
                    Iterator<Memo> it = memos.iterator();
                    while (totalLen > 1000 && it.hasNext()) {
                        Memo oldest = it.next();
                        totalLen -= oldest.getFact().length();
                        mongoTemplate.remove(oldest);
                        it.remove();
                    }
                    if (totalLen > 1000) {
                        return "错误：单条记忆内容过长 (" + content.length() + " 字符)，请精简内容后重试。";
                    }
                }
                Memo memo = new Memo();
                memo.setUserName(username);
                memo.setFact(content);
                memo.setCreateTime(new Date());
                mongoTemplate.save(memo);
                return "环境备忘录 (memory) 新增成功。";
            } else if ("replace".equalsIgnoreCase(action) || "remove".equalsIgnoreCase(action)) {
                if (oldText == null || oldText.isBlank()) {
                    return "错误：需要提供 oldText 参数以匹配要修改的记录。";
                }
                // 查找匹配的记录
                List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(username).and("fact").regex(oldText, "i")), Memo.class);
                if (memos.isEmpty()) {
                    return "错误：未找到匹配 oldText '" + oldText + "' 的备忘录条目。";
                }
                if (memos.size() > 1) {
                    return "错误：匹配到多条记录，oldText 不够唯一，请提供更具体的子串。";
                }
                Memo targetMemo = memos.get(0);
                if ("remove".equalsIgnoreCase(action)) {
                    mongoTemplate.remove(targetMemo);
                    return "环境备忘录 (memory) 删除成功。";
                } else { // replace
                    targetMemo.setFact(targetMemo.getFact().replace(oldText, content));
                    targetMemo.setCreateTime(new Date());
                    mongoTemplate.save(targetMemo);
                    return "环境备忘录 (memory) 替换成功。";
                }
            } else {
                return "未知操作类型 action: " + action;
            }
        }
        return "未知的 target，必须是 'user' 或 'memory'";
    }

    /**
     * 跨会话历史记录搜索工具
     * 替代低效且容易数据串线的自动向量库，改为 AI 主动调用的正则搜索。
     */
    @Tool("跨会话历史记录搜索。当用户询问你们过去聊过什么，或者你需要回忆之前的聊天细节时，调用此工具搜索 MongoDB 中的历史记录。")
    public String session_Search(
            @ToolMemoryId String sessionId,
            @P("搜索关键词，需精炼以提高命中率") String keyword) {

        ChatSession currentSession = chatSessionService.getById(sessionId);
        String username = currentSession.getUserName();

        // 1. 查出该用户的所有会话 ID
        List<ChatSession> sessions = mongoTemplate.find(new Query(Criteria.where("userName").is(username)), ChatSession.class);
        List<String> sessionIds = sessions.stream().map(ChatSession::getId).collect(Collectors.toList());

        if (sessionIds.isEmpty()) return "没有历史记录。";

        // 2. 在 ChatMemoryDocument 中搜索
        Query query = new Query();
        query.addCriteria(Criteria.where("_id").in(sessionIds).and("messagesJson").regex(keyword, "i"));
        query.limit(5);

        List<ChatMemoryDocument> memoryDocs = mongoTemplate.find(query, ChatMemoryDocument.class);

        if (memoryDocs.isEmpty()) {
            return "没有找到包含该关键词的历史对话记录。";
        }
        
        StringBuilder sb = new StringBuilder("找到了以下历史对话记录片段：\n");
        for (ChatMemoryDocument doc : memoryDocs) {
            for (ChatMessage msg : doc.toChatMessages()) {
                String text = msg.toString();
                
                if (text.toLowerCase().contains(keyword.toLowerCase())) {
                    sb.append("[").append(msg.type()).append("]: ").append(text).append("\n");
                }
            }
        }
        
        if (sb.toString().equals("找到了以下历史对话记录片段：\n")) {
            return "在检索到的会话中没有匹配到具体的文本内容。";
        }
        return sb.toString();
    }

    /**
     * 知识库检索工具（父子索引架构）。
     * 用子块做语义检索 → 通过 parentId 回溯父块 → 返回完整上下文给大模型。
     */
    @Tool("从用户的知识库中检索信息。当用户提出与他上传的文档、资料相关的问题时，调用此工具进行语义检索。")
    public String searchKnowledgeBase(
            @ToolMemoryId String sessionId,
            @P("与问题相关的核心语义查询，用自然语言描述") String query) {

        ChatSession session = chatSessionService.getById(sessionId);
        String username = session.getUserName();

        try {
            // 1. 将查询文本做 Embedding
            Embedding queryEmbedding = embeddingModel.embed(query).content();

            // 2. 在 ChromaDB 中语义检索，带 userName 过滤
            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(5)
                    .minScore(0.3)
                    .filter(MetadataFilterBuilder.metadataKey("userName").isEqualTo(username))
                    .build();

            EmbeddingSearchResult<TextSegment> results = knowledgeStore.search(searchRequest);

            if (results.matches().isEmpty()) {
                return "在你的知识库中没有找到与该问题相关的信息。";
            }

            // 3. 收集命中子块的 parentId，回溯父块
            StringBuilder sb = new StringBuilder("从知识库中检索到以下相关内容：\n\n");
            java.util.Set<String> seenParentIds = new java.util.HashSet<>();

            for (var match : results.matches()) {
                TextSegment segment = match.embedded();
                if (segment == null || segment.metadata() == null) continue;

                String parentId = segment.metadata().getString("parentId");
                String fileName = segment.metadata().getString("fileName");

                // 避免重复回溯同一个父块
                if (parentId != null && !seenParentIds.contains(parentId)) {
                    seenParentIds.add(parentId);

                    // 从 MongoDB 取出父块完整内容
                    KnowledgeChunk parentChunk = mongoTemplate.findById(parentId, KnowledgeChunk.class);
                    if (parentChunk != null) {
                        sb.append("--- 来源: ").append(fileName != null ? fileName : "未知文件").append(" ---\n");
                        sb.append(parentChunk.getContent()).append("\n\n");
                    }
                }
            }

            return sb.toString();

        } catch (Exception e) {
            log.error("知识库检索失败", e);
            return "知识库检索出错: " + e.getMessage();
        }
    }

    /**
     * 会话临时文件检索工具。
     * 当用户上传了超大文件（长文），且大模型判断需要从此文件中获取信息时调用。
     */
    @Tool("从当前会话用户上传的超大临时文件中检索信息。当用户询问刚刚上传的大文件内容时，调用此工具检索。")
    public String searchSessionFiles(
            @ToolMemoryId String sessionId,
            @P("与问题相关的语义查询，用自然语言描述") String query) {
            
        ChatSession session = chatSessionService.getById(sessionId);
        if (session == null) {
            return "会话不存在。";
        }
        
        try {
            Embedding queryEmbedding = embeddingModel.embed(query).content();

            // 过滤条件：仅匹配当前 sessionId 且类型为 session_file 的片段
            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(5)
                    .minScore(0.3)
                    .filter(MetadataFilterBuilder.metadataKey("sessionId").isEqualTo(sessionId)
                            .and(MetadataFilterBuilder.metadataKey("type").isEqualTo("session_file")))
                    .build();

            EmbeddingSearchResult<TextSegment> results = knowledgeStore.search(searchRequest);

            if (results.matches().isEmpty()) {
                return "在当前会话的上传文件中没有找到相关信息。";
            }

            StringBuilder sb = new StringBuilder("从上传的大文件中检索到以下相关片段：\n\n");
            for (var match : results.matches()) {
                TextSegment segment = match.embedded();
                if (segment == null || segment.metadata() == null) continue;

                String fileName = segment.metadata().getString("fileName");
                sb.append("--- 来源: ").append(fileName != null ? fileName : "未知文件").append(" ---\n");
                sb.append(segment.text()).append("\n\n");
            }
            return sb.toString();

        } catch (Exception e) {
            log.error("临时文件检索失败", e);
            return "临时文件检索出错: " + e.getMessage();
        }
    }

//    private String parseWeatherResponse(String json) throws Exception {
//        JsonNode root = mapper.readTree(json);
//
//        // 检查 root 下有哪些字段
//        System.out.println("root 字段列表：");
//        root.fieldNames().forEachRemaining(System.out::println);
//
//        // 安全获取字段，加 null 检查
//        JsonNode location = root.get("location");
//        JsonNode current = root.get("current");
//
//        if (location == null || current == null) {
//            throw new Exception("返回数据缺少 location 或 current 节点");
//        }
//
//        JsonNode condition = current.get("condition");
//        if (condition == null) {
//            throw new Exception("返回数据缺少 condition 节点");
//        }
//        // 安全获取文本字段
//        String name = safeGetText(location, "name");
//        String region = safeGetText(location, "region");
//        String country = safeGetText(location, "country");
//        String text = safeGetText(condition, "text");
//        String tempC = safeGetText(current, "temp_c");
//        String feelsLikeC = safeGetText(current, "feelslike_c");
//        String humidity = safeGetText(current, "humidity");
//        String windKph = safeGetText(current, "wind_kph");
//        String windScale = safeGetText(current, "wind_scale");
//        String visKm = safeGetText(current, "vis_km");
//        String pressureMb = safeGetText(current, "pressure_mb");
//        String uv = safeGetText(current, "uv");
//        StringBuilder sb = new StringBuilder();
//        sb.append(name).append(" (").append(region).append(", ").append(country).append(")\n");
//        sb.append("天气状况：").append(text).append("\n");
//        sb.append("温度：").append(tempC).append("°C（体感 ").append(feelsLikeC).append("°C）\n");
//        sb.append("湿度：").append(humidity).append("%\n");
//        sb.append("风速：").append(windKph).append(" km/h（").append(windScale).append("级）\n");
//        sb.append("能见度：").append(visKm).append(" km\n");
//        sb.append("气压：").append(pressureMb).append(" mb\n");
//        sb.append("紫外线指数：").append(uv);
//        return sb.toString();
//    }
//
//    // 安全获取文本字段，避免 NPE
//    private String safeGetText(JsonNode node, String fieldName) {
//        JsonNode field = node.get(fieldName);
//        if (field == null) {
//            System.out.println("警告：字段 [" + fieldName + "] 不存在或为 null");
//            return "未知";
//        }
//        return field.asText();
//    }



    @Tool("获取当前时间。当你需要回复用户当前时间时，你必须在回复中原样输出工具返回的特殊标记，不需要额外解释。")
    public String getNowTime(@P("查询时间的地点，如果不指定则默认为 Beijing, China") String location) {
        if (location == null || location.trim().isEmpty()) {
            location = "Beijing, China";
        }
        String time = java.time.ZonedDateTime.now().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        return String.format("请严格在回复中输出此标签（包含中括号）：[UI:Clock:%s|%s]", time, location);
    }

    @Tool("生成并排版 Word 文档。当用户要求你生成一份文档（如报告、检讨书、文章等），请先在此参数中写好结构化的 Markdown 文本，然后调用此工具进行排版与生成。")
    public String generateWordDocument(
            @P("文档的标题（作为文件名，不需要包含 .docx 后缀）") String title,
            @P("文档的完整正文内容（必须使用标准 Markdown 格式，包含 # 标题、加粗、列表等，以获得最佳排版效果）") String markdownContent) {
        try {
            // 1. 设置 Flexmark 解析器
            MutableDataSet options = new MutableDataSet();
            Parser parser = Parser.builder(options).build();
            Node document = parser.parse(markdownContent);

            // 2. 初始化 Word 模板 (docx4j)
            WordprocessingMLPackage template = DocxRenderer.getDefaultTemplate();
            DocxRenderer renderer = DocxRenderer.builder(options).build();
            
            // 3. 将 Markdown AST 渲染到 Word 中
            renderer.render(document, template);

            // 4. 保存文件到静态资源目录
            String fileName = UUID.randomUUID().toString().substring(0, 8) + "_" + title + ".docx";
            File outDir = new File("static/files");
            if (!outDir.exists()) {
                outDir.mkdirs();
            }
            File outFile = new File(outDir, fileName);
            template.save(outFile);

            // 5. 返回 UI 渲染标签
            String fileUrl = "/files/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
            return String.format("请严格在回复中输出此标签（包含中括号）：[UI:Word:%s.docx|%s]", title, fileUrl);

        } catch (Exception e) {
            log.error("生成 Word 文档失败", e);
            return "Word 文档生成失败：" + e.getMessage();
        }
    }


    // ==================== GitHub 管理工具集 ====================
    // 用户需先在前端绑定 Fine-grained PAT。所有方法以当前登录用户身份执行。

    @Tool("查询当前用户自己的 GitHub 资料(用户名、昵称、Bio、仓库数、关注者等)")
    public String getMyGithubProfile(@ToolMemoryId String sessionId) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getMyProfile(userName);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("查询任意 GitHub 用户或组织的基本信息。当用户问起某个 GitHub 账号资料时调用。")
    public String getGithubUserInfo(
            @ToolMemoryId String sessionId,
            @P("目标 GitHub 用户名或组织名(login),如 'torvalds' 或 'microsoft'") String login) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getUserInfo(userName, login);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出当前用户自己的 GitHub 仓库。当用户问'我有哪些仓库'时调用。")
    public String listMyGithubRepositories(
            @ToolMemoryId String sessionId,
            @P("最多返回的仓库数量,默认 10") Integer limit) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listMyRepositories(userName, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("查看指定 GitHub 仓库的详细信息(stars、forks、issue 数、语言等)。")
    public String getGithubRepositoryInfo(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo',如 'langchain-ai/langchain'") String ownerSlashRepo) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getRepositoryInfo(userName, ownerSlashRepo);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出指定仓库当前处于打开状态的 Issue。")
    public String listGithubIssues(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("最多返回数量,默认 10") Integer limit) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listIssues(userName, ownerSlashRepo, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("在指定 GitHub 仓库创建一个新 Issue。需要用户有该仓库的写权限。")
    public String createGithubIssue(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("Issue 标题") String title,
            @P("Issue 正文,支持 Markdown") String body) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.createIssue(userName, ownerSlashRepo, title, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定仓库的某个 Issue 添加评论。")
    public String commentGithubIssue(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("Issue 编号(纯数字,如 123)") int issueNumber,
            @P("评论内容,支持 Markdown") String body) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.commentIssue(userName, ownerSlashRepo, issueNumber, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出指定仓库当前处于打开状态的 Pull Request。")
    public String listGithubPullRequests(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("最多返回数量,默认 10") Integer limit) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listPullRequests(userName, ownerSlashRepo, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定仓库的某个 Pull Request 添加评论。")
    public String commentGithubPullRequest(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("PR 编号(纯数字)") int prNumber,
            @P("评论内容,支持 Markdown") String body) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.commentPullRequest(userName, ownerSlashRepo, prNumber, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定的 GitHub 仓库点 Star。当用户说'帮我 star 这个仓库'时调用。")
    public String starGithubRepository(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo) {
        String userName = resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.starRepository(userName, ownerSlashRepo);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    /** 通过 sessionId 反查当前登录用户名(工具执行在 LangChain4j 线程,ThreadLocal 不可用) */
    private String resolveUserName(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return null;
        ChatSession session = chatSessionService.getById(sessionId);
        return session == null ? null : session.getUserName();
    }

}
