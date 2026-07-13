package codes.limingjing.aichatdemo.Query;


import jdk.jfr.Description;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

//产出未出库的书名和书id
@Data
@NoArgsConstructor
@AllArgsConstructor
public class bookQuery {
//    @Description("书名")
//    private String title;
//    @Description("书的ISBN号")
//    private String isbn;
    @Description("书的状态（借出/在库）")
    private String status;

}
