package codes.limingjing.aichatdemo.Mapper;

import codes.limingjing.aichatdemo.Pojo.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BookMapper {
    @Select("select title,isbn from books where status = #{status}")
    List<Book> selectBookByStatus(@Param("status") String status);
}
