package com.example.expense.service;

import com.example.expense.entity.User;
import com.example.expense.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @PostConstruct
    public void initUsers() {
        if (userRepository.count() == 0) {
            User user1 = new User();
            user1.setUsername("employee");
            user1.setPassword("123456");
            user1.setName("张三");
            user1.setRole("EMPLOYEE");
            user1.setDepartment("技术部");
            userRepository.save(user1);

            User user2 = new User();
            user2.setUsername("manager");
            user2.setPassword("123456");
            user2.setName("李四");
            user2.setRole("MANAGER");
            user2.setDepartment("技术部");
            userRepository.save(user2);

            User user3 = new User();
            user3.setUsername("finance");
            user3.setPassword("123456");
            user3.setName("王五");
            user3.setRole("FINANCE");
            user3.setDepartment("财务部");
            userRepository.save(user3);

            User user4 = new User();
            user4.setUsername("admin");
            user4.setPassword("123456");
            user4.setName("管理员");
            user4.setRole("ADMIN");
            user4.setDepartment("行政部");
            userRepository.save(user4);
        }
    }

    public Map<String, Object> login(String username, String password) {
        Optional<User> userOpt = userRepository.findByUsernameAndPassword(username, password);
        Map<String, Object> result = new HashMap<>();
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            result.put("success", true);
            result.put("user", user);
        } else {
            result.put("success", false);
            result.put("message", "用户名或密码错误");
        }
        return result;
    }

    public User getById(Long id) {
        return userRepository.findById(id).orElse(null);
    }

    public List<User> getAll() {
        return userRepository.findAll();
    }
}
