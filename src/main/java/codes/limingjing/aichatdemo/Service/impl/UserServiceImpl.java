package codes.limingjing.aichatdemo.Service.impl;

import codes.limingjing.aichatdemo.Mapper.UserMapper;
import codes.limingjing.aichatdemo.Pojo.User;
import codes.limingjing.aichatdemo.Service.UserService;
import codes.limingjing.aichatdemo.Util.BCryptUtil;
import codes.limingjing.aichatdemo.Util.JwtUtil;
import codes.limingjing.aichatdemo.Vo.UserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;

@Service
public class UserServiceImpl implements UserService {


    @Autowired
    private UserMapper userMapper;
    @Override
    public UserVo login(User user) {
        String username = user.getUserName();
        String password = user.getPassword();
        //查询用户是否存在
        User userByUsername = userMapper.getUserByUsername(username);
        if (userByUsername == null) {
            return null;
        }
        //验证密码是否正确
        String hashedPassword = userByUsername.getPassword();
        if(!BCryptUtil.verifyPassword(password,hashedPassword)){
            return null;
        }
        //生成jwt
        HashMap<String,Object> claims = new HashMap<>();
        claims.put("username",username);
        String token = JwtUtil.createJWT("limingjing6666",7200000,claims);
        UserVo userVo = new UserVo();
        userVo.setUserName(username);
        userVo.setJwt(token);
        return userVo;



    }

    @Override
    public String register(User user) {
        String username = user.getUserName();
        String password = user.getPassword();

        //1.判断用户是否已经存在
        User userByUsername = userMapper.getUserByUsername(username);
        if(userByUsername != null){
            return "用户已经存在，无需注册";
        }
        //2.加密密码
        String hashedPassword = BCryptUtil.encodePassword(password);
        User user1 = new User();
        user1.setUserName(username);
        user1.setPassword(hashedPassword);
        Integer result = userMapper.insertUser(user1);
        if(result == 1){
            return "注册成功！";
        }else {
            return "注册失败！";
        }


    }
}
