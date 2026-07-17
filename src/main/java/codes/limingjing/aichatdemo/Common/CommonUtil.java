package codes.limingjing.aichatdemo.Common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class CommonUtil {

    private static final ObjectMapper mapper = new ObjectMapper();
    public static String parseWeatherResponse(String json) throws Exception {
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

        // 新增：要求大模型原样输出 UI 标签，用于触发前端天气组件
        sb.append("\n\n请严格在回复末尾原样输出此标签（包含中括号）：[UI:Weather:")
          .append(name).append("|")
          .append(text).append("|")
          .append(tempC)
          .append("]");

        return sb.toString();
    }



    private static String safeGetText(JsonNode node, String fieldName) {
        JsonNode field = node.get(fieldName);
        if (field == null) {
            System.out.println("警告：字段 [" + fieldName + "] 不存在或为 null");
            return "未知";
        }
        return field.asText();
    }
}
