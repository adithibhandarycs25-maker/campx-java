package com.campx.service;

import com.campx.config.AppProperties;
import com.campx.dao.UserDao;
import com.campx.exception.BadRequestException;
import com.campx.exception.ConflictException;
import com.campx.exception.ForbiddenException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.exception.TooManyRequestsException;
import com.campx.exception.UnauthorizedException;
import com.campx.model.dto.UserView;
import com.campx.model.enums.RecoveryQuestion;
import com.campx.model.user.User;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implements authentication, authorization, password changes, and offline password recovery.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final Pattern BEARER_PATTERN = Pattern.compile("^Bearer\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final String SUSPENDED_MESSAGE = "This account is suspended. Contact the CampX administrator.";

    private final UserDao userDao;
    private final PasswordHasher passwordHasher;
    private final JwtTokenService jwtTokenService;
    private final RecoveryRateLimiter rateLimiter;
    private final AppProperties properties;

    public AuthServiceImpl(
            UserDao userDao,
            PasswordHasher passwordHasher,
            JwtTokenService jwtTokenService,
            RecoveryRateLimiter rateLimiter,
            AppProperties properties
    ) {
        this.userDao = userDao;
        this.passwordHasher = passwordHasher;
        this.jwtTokenService = jwtTokenService;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    @Override
    public Map<String, Object> register(Map<String, Object> body) {
        String name = stringField(body, "name").trim();
        String email = ValidationUtils.normalizeEmail(stringField(body, "email"));
        String studentId = stringField(body, "studentId").trim();
        String college = stringField(body, "college").trim();
        String password = rawStringField(body, "password");
        String questionText = stringField(body, "securityQuestion").trim();
        String answer = ValidationUtils.normalizeAnswer(rawStringField(body, "securityAnswer"));

        if (!ValidationUtils.isCollegeEmail(email)) {
            throw new ForbiddenException(ValidationUtils.DOMAIN_REGISTER_ERROR);
        }
        if (name.length() < 2 || name.length() > 60
                || studentId.isEmpty() || studentId.length() > 30
                || college.length() < 2 || college.length() > 80
                || password.length() < 8 || password.length() > 200) {
            throw new BadRequestException(
                    "Enter a valid name, college email, student ID, college, and password (8–200 characters).");
        }
        RecoveryQuestion question = RecoveryQuestion.fromPrompt(questionText)
                .orElseThrow(() -> new BadRequestException(
                        "Pick a recovery question so you can reset a forgotten password."));
        if (answer.length() < 2 || answer.length() > 100) {
            throw new BadRequestException("Enter a recovery answer of 2–100 characters.");
        }

        userDao.insert(
                ValidationUtils.newId(),
                email,
                name,
                studentId,
                college,
                passwordHasher.hash(password),
                question.getPrompt(),
                passwordHasher.hash(answer),
                Instant.now().toString()
        );
        return Map.of("message", "Your account is ready. Log in to continue.");
    }

    @Override
    public Map<String, Object> login(Map<String, Object> body) {
        String email = ValidationUtils.normalizeEmail(stringField(body, "email"));
        String password = rawStringField(body, "password");

        if (!ValidationUtils.isCollegeEmail(email)) {
            throw new ForbiddenException(ValidationUtils.DOMAIN_LOGIN_ERROR);
        }
        User user = userDao.findByEmail(email)
                .filter(u -> passwordHasher.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Email or password is incorrect."));
        if (user.isSuspended()) {
            throw new ForbiddenException(SUSPENDED_MESSAGE);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", getCurrentUserView(user));
        result.put("token", jwtTokenService.createToken(user.getId()));
        return result;
    }

    @Override
    public User authenticate(String authorizationHeader) {
        if (authorizationHeader == null) {
            throw new UnauthorizedException("Please log in to continue.");
        }
        Matcher matcher = BEARER_PATTERN.matcher(authorizationHeader);
        if (!matcher.matches()) {
            throw new UnauthorizedException("Please log in to continue.");
        }
        String userId = jwtTokenService.verifyAndExtractUserId(matcher.group(1))
                .orElseThrow(() -> new UnauthorizedException("Please log in to continue."));
        User user = userDao.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Please log in to continue."));
        if (user.isSuspended()) {
            throw new ForbiddenException(SUSPENDED_MESSAGE);
        }
        return user;
    }

    @Override
    public User requireAdmin(String authorizationHeader) {
        User user = authenticate(authorizationHeader);
        if (!user.canModerate()) {
            throw new ForbiddenException("Administrators only.");
        }
        return user;
    }

    @Override
    public UserView getCurrentUserView(User user) {
        boolean effectiveAdmin = user.isAdmin() || properties.isConfiguredAdmin(user.getEmail());
        return UserView.from(user, effectiveAdmin);
    }

    @Override
    public Map<String, Object> changePassword(User user, Map<String, Object> body) {
        String current = rawStringField(body, "currentPassword");
        String next = rawStringField(body, "newPassword");
        String questionText = stringField(body, "securityQuestion").trim();
        String answer = ValidationUtils.normalizeAnswer(rawStringField(body, "securityAnswer"));

        boolean changingPassword = !next.isEmpty();
        boolean changingQuestion = !questionText.isEmpty();
        if (!changingPassword && !changingQuestion) {
            throw new BadRequestException("Enter a new password or pick a recovery question.");
        }
        if (changingPassword && (next.length() < 8 || next.length() > 200)) {
            throw new BadRequestException("Choose a new password of 8–200 characters.");
        }
        if (changingPassword && next.equals(current)) {
            throw new BadRequestException("The new password must be different from the current one.");
        }
        RecoveryQuestion question = null;
        if (changingQuestion) {
            question = RecoveryQuestion.fromPrompt(questionText)
                    .orElseThrow(() -> new BadRequestException("Pick one of the listed recovery questions."));
            if (answer.length() < 2 || answer.length() > 100) {
                throw new BadRequestException("Enter a recovery answer of 2–100 characters.");
            }
        }

        User stored = userDao.findById(user.getId())
                .filter(u -> passwordHasher.matches(current, u.getPasswordHash()))
                .orElseThrow(() -> new BadRequestException("Your current password is incorrect."));

        if (changingPassword) {
            userDao.updatePassword(stored.getId(), passwordHasher.hash(next));
        }
        if (question != null) {
            userDao.updateRecoveryQuestion(stored.getId(), question.getPrompt(), passwordHasher.hash(answer));
        }

        String savedQuestion = userDao.findById(stored.getId())
                .map(User::getSecurityQuestion)
                .orElse("");
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", changingPassword
                ? "Password updated. Use the new one next time you sign in."
                : "Recovery question saved.");
        response.put("securityQuestion", savedQuestion == null ? "" : savedQuestion);
        return response;
    }

    @Override
    public Map<String, Object> lookupRecovery(Map<String, Object> body) {
        String email = ValidationUtils.normalizeEmail(stringField(body, "email"));
        if (!ValidationUtils.isCollegeEmail(email)) {
            throw new ForbiddenException(ValidationUtils.DOMAIN_LOGIN_ERROR);
        }
        User user = userDao.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("No CampX account uses that email."));
        if (user.getSecurityQuestion() == null || user.getSecurityQuestion().isBlank()) {
            throw new ConflictException(
                    "This account has no recovery question yet. Log in, open My requests → Change password, and pick one there.");
        }
        return Map.of("question", user.getSecurityQuestion());
    }

    @Override
    public Map<String, Object> resetRecovery(Map<String, Object> body) {
        String email = ValidationUtils.normalizeEmail(stringField(body, "email"));
        String answer = ValidationUtils.normalizeAnswer(rawStringField(body, "securityAnswer"));
        String next = rawStringField(body, "newPassword");

        if (!ValidationUtils.isCollegeEmail(email)) {
            throw new ForbiddenException(ValidationUtils.DOMAIN_LOGIN_ERROR);
        }
        if (next.length() < 8 || next.length() > 200) {
            throw new BadRequestException("Choose a new password of 8–200 characters.");
        }
        if (rateLimiter.isBlocked(email)) {
            throw new TooManyRequestsException("Too many wrong answers. Wait 15 minutes, then try again.");
        }

        Optional<User> maybeUser = userDao.findByEmail(email);
        if (maybeUser.isEmpty()
                || maybeUser.get().getSecurityQuestion() == null
                || maybeUser.get().getSecurityQuestion().isBlank()
                || maybeUser.get().getSecurityAnswerHash() == null
                || maybeUser.get().getSecurityAnswerHash().isBlank()) {
            throw new BadRequestException("This account cannot be recovered with a security question.");
        }

        User user = maybeUser.get();
        if (answer.isEmpty() || !passwordHasher.matches(answer, user.getSecurityAnswerHash())) {
            rateLimiter.recordFailure(email);
            throw new BadRequestException("That answer does not match. Check your spelling and try again.");
        }

        rateLimiter.clear(email);
        userDao.updatePassword(user.getId(), passwordHasher.hash(next));
        return Map.of("message", "Password reset. Log in with your new password.");
    }

    private String stringField(Map<String, Object> body, String key) {
        return rawStringField(body, key);
    }

    private String rawStringField(Map<String, Object> body, String key) {
        if (body == null || !body.containsKey(key) || body.get(key) == null) {
            return "";
        }
        return String.valueOf(body.get(key));
    }
}
