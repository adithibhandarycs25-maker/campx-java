package com.campx.service;

import com.campx.model.dto.UserView;
import com.campx.model.user.User;

import java.util.Map;

public interface AuthService {

    Map<String, Object> register(Map<String, Object> body);

    Map<String, Object> login(Map<String, Object> body);

    User authenticate(String authorizationHeader);

    User requireAdmin(String authorizationHeader);

    UserView getCurrentUserView(User user);

    Map<String, Object> changePassword(User user, Map<String, Object> body);

    Map<String, Object> lookupRecovery(Map<String, Object> body);

    Map<String, Object> resetRecovery(Map<String, Object> body);
}
