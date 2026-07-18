package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.mapper.UserMapper;
import codes.limingjing.aichatdemo.pojo.User;
import codes.limingjing.aichatdemo.service.UserService;
import codes.limingjing.aichatdemo.util.BCryptUtil;
import codes.limingjing.aichatdemo.util.JwtUtil;
import codes.limingjing.aichatdemo.vo.UserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;

@Service
public class UserServiceImpl implements UserService {
    @Value("${jwt.token-secret}")
    private String secretKey;

    @Value("${jwt.token-ttl}")
    private long secretTtl;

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
        String token = JwtUtil.createJWT(secretKey, secretTtl, claims);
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
