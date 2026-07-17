package codes.limingjing.aichatdemo.controller;

import codes.limingjing.aichatdemo.pojo.User;
import codes.limingjing.aichatdemo.service.UserService;
import codes.limingjing.aichatdemo.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/api/user")
@Slf4j
public class AuthController {

    @Autowired
    private UserService userService;


    @PostMapping("/login")
    public UserVo login(@RequestBody User user) {

        UserVo login = userService.login(user);
        log.info("jwt:{}", login.getJwt());
        return login;
    }


    @PostMapping("/register")
    public String  register(@RequestBody User user) {
        return userService.register(user);
    }

}
