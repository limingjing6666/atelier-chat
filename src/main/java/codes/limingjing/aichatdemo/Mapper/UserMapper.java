package codes.limingjing.aichatdemo.Mapper;


import codes.limingjing.aichatdemo.Pojo.User;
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
