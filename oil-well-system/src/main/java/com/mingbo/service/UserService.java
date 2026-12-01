package com.mingbo.service;

import com.mingbo.pojo.PasswordDTO;
import com.mingbo.pojo.User;

import java.util.List;

public interface UserService {

    User getByUsernameAndPassword(String username, String password);

    User selectByName(String username);

    User getById(Long id);

    User getUserPublicInfo(long id);

    void addUser(User user);

    void updateUserAvatar(User user);

    /** 按主键更新资料，调用方必须自己确定 id 来自登录态。 */
    void updateUserAvatarById(User user);

    void updateUsername(String oldUsername, String newUsername);

    void updatePasswordByUsername(PasswordDTO passwordDTO);

    void deleteByIds(Long[] ids);

    void deleteById(Long id);

    List<User> listAll();

    void updateRole(Long id, String role);

    void updateStatus(Long id, Integer status);
}
