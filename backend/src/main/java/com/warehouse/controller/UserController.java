package com.warehouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.JwtUtil;
import com.warehouse.common.Result;
import com.warehouse.entity.User;
import com.warehouse.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // 登录失败计数: username -> {count, lockUntil}
    private final ConcurrentHashMap<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final long LOCK_DURATION_MS = 15 * 60 * 1000; // 15分钟

    private static class LoginAttempt {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long lockUntil = 0;
    }

    @PostMapping
    public Result save(@RequestBody User user) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", user.getUsername());
        if (userMapper.selectOne(queryWrapper) != null) {
            return Result.error("用户名已存在");
        }
        // 强制设置默认角色为 user，不允许前端指定角色
        user.setRole("user");
        // 使用 BCrypt 加密密码
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userMapper.insert(user);
        return Result.success();
    }

    @PutMapping
    public Result update(@RequestBody User user) {
        if (user == null || user.getId() == null) {
            return Result.error("用户ID不能为空");
        }
        // 检查用户是否存在
        User existing = userMapper.selectById(user.getId());
        if (existing == null) {
            return Result.error("用户不存在");
        }
        // 如果传入了用户名，检查是否与其他用户重复
        if (user.getUsername() != null && !user.getUsername().isEmpty()) {
            QueryWrapper<User> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("username", user.getUsername()).ne("id", user.getId());
            if (userMapper.selectOne(queryWrapper) != null) {
                return Result.error("用户名已存在");
            }
        }
        // 如果传入了密码，进行加密处理
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        // 不允许通过此接口修改角色
        user.setRole(null);
        userMapper.updateById(user);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        userMapper.deleteById(id);
        return Result.success();
    }

    @GetMapping
    public Result findPage(@RequestParam(defaultValue = "1") Integer pageNum,
                              @RequestParam(defaultValue = "10") Integer pageSize,
                              @RequestParam(defaultValue = "") String search) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.like("username", search);
        Page<User> page = userMapper.selectPage(new Page<>(pageNum, pageSize), queryWrapper);
        return Result.success(page);
    }

    @PostMapping("/login")
    public Result login(@RequestBody User user) {
        if (user == null || user.getUsername() == null) {
            return Result.error("请求数据无效");
        }

        // 检查账号是否被锁定
        LoginAttempt attempt = loginAttempts.get(user.getUsername());
        if (attempt != null && attempt.lockUntil > System.currentTimeMillis()) {
            long remaining = (attempt.lockUntil - System.currentTimeMillis()) / 1000 / 60;
            return Result.error("账号已被锁定，请 " + remaining + " 分钟后重试");
        }
        if (attempt != null && attempt.lockUntil > 0 && attempt.lockUntil <= System.currentTimeMillis()) {
            // 锁定已过期，重置计数
            loginAttempts.remove(user.getUsername());
            attempt = null;
        }

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", user.getUsername());
        User loginUser = userMapper.selectOne(queryWrapper);
        if (loginUser == null) {
            recordLoginFailure(user.getUsername());
            return Result.error("用户不存在");
        }
        // 使用 BCrypt 验证密码
        if (!passwordEncoder.matches(user.getPassword(), loginUser.getPassword())) {
            recordLoginFailure(user.getUsername());
            return Result.error("密码错误");
        }

        // 登录成功，清除失败记录
        loginAttempts.remove(user.getUsername());

        String token = jwtUtil.generateToken(loginUser.getUsername(), loginUser.getRole());

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("username", loginUser.getUsername());
        result.put("role", loginUser.getRole());
        return Result.success(result);
    }

    private void recordLoginFailure(String username) {
        LoginAttempt attempt = loginAttempts.computeIfAbsent(username, k -> new LoginAttempt());
        int failures = attempt.count.incrementAndGet();
        if (failures >= MAX_LOGIN_ATTEMPTS) {
            attempt.lockUntil = System.currentTimeMillis() + LOCK_DURATION_MS;
        }
    }

    @PostMapping("/register")
    public Result register(@RequestBody User user) {
        // 检查用户名是否已存在
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", user.getUsername());
        if (userMapper.selectOne(queryWrapper) != null) {
            return Result.error("用户名已存在");
        }

        // 强制设置默认角色为 user
        user.setRole("user");
        // 使用 BCrypt 加密密码
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        userMapper.insert(user);
        return Result.success("注册成功");
    }

    @GetMapping("/stats")
    public Result getStats() {
        List<User> users = userMapper.selectList(null);
        Map<String, Object> result = new HashMap<>();
        result.put("totalUsers", users.size());
        return Result.success(result);
    }

    /**
     * 获取当前登录用户信息
     */
    @GetMapping("/me")
    public Result getCurrentUser(HttpServletRequest request) {
        String username = (String) request.getAttribute("username");
        if (username == null) {
            return Result.error(401, "未登录");
        }
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        User user = userMapper.selectOne(queryWrapper);
        if (user == null) {
            return Result.error("用户不存在");
        }
        // 只返回脱敏信息
        Map<String, Object> info = new HashMap<>();
        info.put("username", user.getUsername());
        info.put("role", user.getRole());
        return Result.success(info);
    }
}
