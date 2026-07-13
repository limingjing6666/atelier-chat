package codes.limingjing.aichatdemo.Pojo;


import jdk.jfr.Description;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Description("某人的基本信息")
public class Person {
    @Description("某个人的姓名")
    String name;
    @Description("某个人的年龄")
    String age;
    @Description("某个人的居住地址")
    String address;
    @Description("某人的爱好")
    String hobby;

}
