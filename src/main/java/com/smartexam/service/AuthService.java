package com.smartexam.service;

import com.smartexam.dao.UserDao;
import com.smartexam.model.User;
import com.smartexam.util.Password;
import com.smartexam.util.Validator;

public final class AuthService {
    private final UserDao users;
    public AuthService(UserDao users){this.users=users;}
    public User register(String username,String password){
        username=Validator.required(username,"Tên đăng nhập").toLowerCase(java.util.Locale.ROOT);password=Validator.required(password,"Mật khẩu");
        if(username.length()<3||username.length()>32)throw new IllegalArgumentException("Tên đăng nhập phải dài 3-32 ký tự");
        if(!username.matches("[A-Za-z0-9_.-]+"))throw new IllegalArgumentException("Tên đăng nhập chứa ký tự không hợp lệ");
        if(password.length()<6)throw new IllegalArgumentException("Mật khẩu phải có ít nhất 6 ký tự");
        if(users.findByUsername(username).isPresent())throw new IllegalArgumentException("Tên đăng nhập đã tồn tại");
        return users.createStudent(username,Password.hash(password));
    }
    public User login(String username,String password){User user=users.findByUsername(Validator.required(username,"Tên đăng nhập")).orElseThrow(()->new IllegalArgumentException("Sai tên đăng nhập hoặc mật khẩu"));if(!Password.verify(password,user.getPasswordHash()))throw new IllegalArgumentException("Sai tên đăng nhập hoặc mật khẩu");return user;}
}
