package codes.limingjing.aichatdemo.mapper;


import codes.limingjing.aichatdemo.pojo.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {


    @Select("select * from users where username = #{username}")
    User getUserByUsername(String username);

    @Insert("insert into users(username, password) values (#{userName},#{password})")
    Integer insertUser(User user);
}
