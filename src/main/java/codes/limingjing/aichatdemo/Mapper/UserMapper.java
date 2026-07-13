package codes.limingjing.aichatdemo.Mapper;


import codes.limingjing.aichatdemo.Pojo.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {


    @Select("select * from user where username = #{username}")
    User getUserByUsername(String username);

    @Insert("insert into user(username, password) values (#{username},#{password})")
    Integer updateUser(User user);
}
