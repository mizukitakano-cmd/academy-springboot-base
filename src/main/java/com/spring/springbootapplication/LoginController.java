package com.spring.springbootapplication;

import java.util.Collections;
import java.util.regex.Pattern;
import java.util.Collections;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Controller
public class LoginController {

    @org.springframework.beans.factory.annotation.Autowired private UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    //ログイン画面を表示する
    @GetMapping("/login")
    public String showLoginPage(@RequestParam(value = "error", required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("loginError", "メールアドレス、もしくはパスワードが間違っています");
        }
        return "login";
    }

    //個別バリデーション
    @PostMapping("/login-validation")
    public String loginValidation(
        @RequestParam("username") String email,
        @RequestParam("password") String password,
        RedirectAttributes redirectAttributes,
        jakarta.servlet.http.HttpServletRequest request,
        jakarta.servlet.http.HttpServletResponse response
    ) {
        //アドレス未入力のチェック
        if (email == null || email.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("loginError", "メールアドレスを入力してください");
            return "redirect:/login";
        }

        //形式チェック
        String emailPattern = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$";
        if (!Pattern.matches(emailPattern, email)) {
            redirectAttributes.addFlashAttribute("loginError", "メールアドレスが正しい形式ではありません");
            return "redirect:/login";
        }

        //パスワードの未入力チェック
        if (password == null || password.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("loginError", "パスワードを入力してください");
            return "redirect:/login";
        }

        try {
            // 1. DBからメールアドレスで本物のユーザーを取得
            User dbUser = userRepository.findByEmail(email.trim()).orElse(null);
            if (dbUser == null) {
                redirectAttributes.addFlashAttribute("loginError", "メールアドレス、もしくはパスワードが間違っています");
                return "redirect:/login";
            }

            // パスワード照合（BCrypt暗号化済み、または平文のどちらかで一致すればOK）
            String savedPassword = dbUser.getPassword();
            boolean isPasswordMatch = false;

            if (savedPassword != null && savedPassword.startsWith("$2a$")) {
                isPasswordMatch = passwordEncoder.matches(password, savedPassword);
            } else if (savedPassword != null && savedPassword.equals(password)) {
                isPasswordMatch = true;
                // 次回から安全に使えるよう暗号化して上書き保存
                dbUser.setPassword(passwordEncoder.encode(password));
                userRepository.save(dbUser);
            }

            if (!isPasswordMatch) {
                redirectAttributes.addFlashAttribute("loginError", "メールアドレス、もしくはパスワードが間違っています");
                return "redirect:/login";
            }

            UserDetails userDetails =
                new org.springframework.security.core.userdetails.User(dbUser.getEmail(), "", Collections.emptyList());

            // 2. 認証トークンを作成
            Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                Collections.emptyList()
            );
            
             // 3. 新しいSecurityContextを作成して認証情報をセット
            org.springframework.security.core.context.SecurityContext context =
                SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);

            // 4. Spring Security 6 標準の方法でセッションへ確実に保存
            new HttpSessionSecurityContextRepository().saveContext(context, request, response);

        } catch (Exception e) {
            e.printStackTrace();
            return "redirect:/login";
        }

        return "redirect:/top";
    }

    //TOPページの表示
    @GetMapping("/top")
    public String showTopPage(
        @org.springframework.security.core.annotation.AuthenticationPrincipal UserDetails userDetails,
        Model model
    ) {
        // 初期値としての自己紹介文を入れておく変数を、最初は空で用意
        String dbIntroduction = "";
        String finalImagePath = null;

        if (userDetails != null) {
            // ログイン中のメールアドレスを使って、DBからユーザーの氏名を取得
            String email = userDetails.getUsername();
            User user = userRepository.findByEmail(email).orElse(null);
            
            if (user != null) {
                // 画面の ${username} にメールアドレスではなく「氏名」をセット
                model.addAttribute("username", user.getName());
                
                // DBから本物の自己紹介文を確実に取得してキープします。
                if (user.getIntroduction() != null) {
                    dbIntroduction = user.getIntroduction();
                }

                if (user.getImagePath() != null) {
                    finalImagePath = user.getImagePath();
                }
            } else {
                model.addAttribute("username", email);
            }
        } else {
            model.addAttribute("username", "ゲスト");
        }

        // 3. 綺麗に解きほぐした本物のデータを top.html へストレートに引き渡す
        model.addAttribute("introduction", dbIntroduction);
        model.addAttribute("imagePath", finalImagePath);

        return "top";
    }
}