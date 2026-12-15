package com.mingbo.controller;


import com.mingbo.interceptor.LoginCheckInterceptor;
import com.mingbo.pojo.PasswordDTO;
import com.mingbo.pojo.Result;
import com.mingbo.pojo.User;
import com.mingbo.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/personal")
@Slf4j
public class PersonalController {

    @Autowired
    private UserService userService;

    @Value("${upload.dir:}")
    private String uploadDir;

    private String getUploadDir() {
        if (!uploadDir.isEmpty()) return uploadDir;
        // 默认使用项目根目录下的 assets 文件夹
        String userDir = System.getProperty("user.dir");
        return userDir + File.separator + "assets";
    }

    /**
     * 根据用户名查找用户信息
     * @param username
     * @return
     */
    @RequestMapping("/userinfo")
    public Result selectByUsername(@RequestParam("username") String username) {
        User user = userService.selectByName(username);
        if (user != null) {
            // 任何登录用户都能查到这个接口，密码（明文）绝不能出现在响应里
            user.setPassword(null);
            return Result.success(user);
        }
        return Result.error("error");
    }

    /**
     * 更新用户信息
     *
     * 目标行必须由登录态决定：以前直接拿请求体里的 username 做 where 条件，
     * 任何人改一个 username 就能改写别人的密码和角色。
     */
    @PutMapping("profile")
    public Result userUpdateInfo(@RequestBody User user,
                                 @RequestAttribute(value = LoginCheckInterceptor.LOGIN_USER_ID,
                                         required = false) Long loginUserId) {
        if (loginUserId == null) {
            return Result.error("NOT_LOGIN");
        }
        log.info("更新用户信息，用户 ID：{}", loginUserId);
        user.setId(loginUserId);
        // 账号、密码、角色、启停用各有专用接口，资料接口一律不碰
        user.setUsername(null);
        user.setPassword(null);
        user.setRole(null);
        user.setStatus(null);
        userService.updateUserAvatarById(user);
        return Result.success();
    }

    /**
     * 上传头像或背景图
     * @param file
     * @param type avatar 或 background
     * @param username
     * @return
     */
    @PostMapping("/upload")
    public Result uploadFile(@RequestParam("file") MultipartFile file,
                             @RequestParam("type") String type,
                             @RequestParam(value = "username", required = false) String username,
                             @RequestAttribute(value = LoginCheckInterceptor.LOGIN_USERNAME,
                                     required = false) String loginUsername) {
        String error = CommonController.validateFile(file);
        if (error != null) {
            return Result.error(error);
        }

        // 目标用户取自登录态，避免把别人的头像/背景覆盖掉
        String owner = loginUsername != null && !loginUsername.isEmpty() ? loginUsername : username;
        if (owner == null || owner.isEmpty()) {
            return Result.error("NOT_LOGIN");
        }

        try {
            String dirPath = getUploadDir();
            // 确保 assets 目录存在
            File dir = new File(dirPath);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            // 生成唯一文件名
            String originalName = file.getOriginalFilename();
            String ext = originalName != null ? originalName.substring(originalName.lastIndexOf(".")) : ".jpg";
            String filename = type + "_" + owner + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;
            File dest = new File(dir, filename);
            log.info("上传文件到: {}", dest.getAbsolutePath());
            file.transferTo(dest);

            String filePath = "/assets/" + filename;

            // 更新用户记录
            User user = new User();
            user.setUsername(owner);
            if ("avatar".equals(type)) {
                user.setAvatar(filePath);
            } else if ("background".equals(type)) {
                user.setBackground(filePath);
            }
            userService.updateUserAvatar(user);

            return Result.success(filePath);
        } catch (IOException e) {
            log.error("文件上传失败", e);
            return Result.error("上传失败");
        }
    }

    /**
     * 更新用户名
     * @param req
     * @return
     */
    @PostMapping("/updateUsername")
    public Result updateUsername(@RequestBody java.util.Map<String, String> req) {
        String oldUsername = req.get("oldUsername");
        String newUsername = req.get("newUsername");
        if (oldUsername == null || newUsername == null || newUsername.trim().isEmpty()) {
            return Result.error("参数错误");
        }
        userService.updateUsername(oldUsername, newUsername);
        return Result.success();
    }

    /**
     * 更新用户密码
     * @param passwordDTO
     * @return
     */
    @RequestMapping("/updatepwd")
    public Result updatePassword(@RequestBody PasswordDTO passwordDTO) {
        String old_pwd = passwordDTO.getOld_pwd();
        String username = passwordDTO.getUsername();
        String new_pwd = passwordDTO.getNew_pwd();
        String re_pwd = passwordDTO.getRe_pwd();
        if (new_pwd == null || new_pwd.isBlank() || !new_pwd.equals(re_pwd)) {
            return Result.error("error");
        }
        User user = userService.getByUsernameAndPassword(username, old_pwd);
        if (user != null) {
            userService.updatePasswordByUsername(passwordDTO);
            return Result.success();
        }
        return Result.error("error");
    }

}


