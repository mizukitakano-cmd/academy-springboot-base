package com.spring.springbootapplication;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;

@Controller
public class ItemController {

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private UserRepository userRepository;

    // 1. 学習時間編集（一覧）画面の表示
    @GetMapping("/skill-edit")
    public String showSkillEditPage(
        @RequestParam(value = "month", required = false) String monthStr,
        @AuthenticationPrincipal UserDetails userDetails,
        Model model
    ) {
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);

        Map<String, String> monthOptions = new LinkedHashMap<>();
        DateTimeFormatter labelFormatter = DateTimeFormatter.ofPattern("M月");

        for (int i = 0; i < 3; i++) {
            LocalDate targetMonth = currentMonth.minusMonths(i);
            monthOptions.put(targetMonth.toString(), targetMonth.format(labelFormatter));
        }

        LocalDate selectedMonth = currentMonth;
        if (monthStr != null && monthOptions.containsKey(monthStr)) {
            selectedMonth = LocalDate.parse(monthStr);
        }

        List<Item> items = new ArrayList<>();
        if (userDetails != null) {
            User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
            if (user != null) {
                items = itemRepository.findByUserIdAndStudyDate(user.getId(), selectedMonth);
            }
        }

        List<Item> backendItems = items.stream()
            .filter(item -> "バックエンド".equals(item.getCategory()))
            .collect(Collectors.toList());

        List<Item> frontendItems = items.stream()
            .filter(item -> "フロントエンド".equals(item.getCategory()))
            .collect(Collectors.toList());

        List<Item> infraItems = items.stream()
            .filter(item -> "インフラ".equals(item.getCategory()))
            .collect(Collectors.toList());

        model.addAttribute("monthOptions", monthOptions);
        model.addAttribute("selectedMonth", selectedMonth.toString());
        model.addAttribute("backendItems", backendItems);
        model.addAttribute("frontendItems", frontendItems);
        model.addAttribute("infraItems", infraItems);

        return "skill-edit";
    }

    // 2. 学習時間の更新処理
    @PostMapping("/skill-update")
    public String updateStudyTime(
        @RequestParam("id") Long id,
        @RequestParam("studyTime") Integer studyTime,
        @RequestParam("month") String month,
        RedirectAttributes redirectAttributes
    ) {
        Item item = itemRepository.findById(id).orElse(null);

        if (item != null && studyTime != null) {
            item.setStudyTime(studyTime);
            itemRepository.save(item);

            redirectAttributes.addFlashAttribute("isUpdated", true);
            redirectAttributes.addFlashAttribute("updatedItemName", item.getName());
            redirectAttributes.addFlashAttribute("updatedStudyTime", item.getStudyTime());
        }

        return "redirect:/skill-edit?month=" + month;
    }

    // 3. 新規項目追加画面の表示
    @GetMapping("/skill-new")
    public String showSkillNewPage(
        @RequestParam("category") String category,
        @RequestParam("month") String month,
        Model model
    ) {
        ItemForm itemForm = new ItemForm();
        itemForm.setCategory(category);
        itemForm.setMonth(month);

        model.addAttribute("itemForm", itemForm);
        return "skill-new";
    }

    // 4. 新規項目の登録処理
    @PostMapping("/skill-create")
    public String createSkillItem(
        @Valid @ModelAttribute("itemForm") ItemForm itemForm,
        BindingResult bindingResult,
        @AuthenticationPrincipal UserDetails userDetails,
        Model model
    ) {
        User user = null;
        if (userDetails != null) {
            user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        }

        LocalDate targetMonth = LocalDate.parse(itemForm.getMonth());

        if (user != null && itemForm.getName() != null && !itemForm.getName().isBlank()) {
            boolean isDuplicate = itemRepository.existsByUserIdAndStudyDateAndName(
                user.getId(),
                targetMonth,
                itemForm.getName()
            );
            if (isDuplicate) {
                bindingResult.rejectValue(
                    "name",
                    "duplicate",
                    itemForm.getName() + "は既に登録されています"
                );
            }
        }

        Integer parsedStudyTime = null;
        if (!bindingResult.hasFieldErrors("studyTime")) {
            try {
                parsedStudyTime = Integer.valueOf(itemForm.getStudyTime());
            } catch (NumberFormatException e) {
                bindingResult.rejectValue(
                    "studyTime",
                    "invalid",
                    "学習時間は0以上の数字で入力してください"
                );
            }
        }

        if (bindingResult.hasErrors()) {
            return "skill-new";
        }

        if (user != null) {
            Item newItem = new Item();
            newItem.setUserId(user.getId());
            newItem.setCategory(itemForm.getCategory());
            newItem.setName(itemForm.getName());
            newItem.setStudyTime(parsedStudyTime);
            newItem.setStudyDate(targetMonth);
            itemRepository.save(newItem);
        }

        model.addAttribute("isCreated", true);
        model.addAttribute("createdCategory", itemForm.getCategory());
        model.addAttribute("createdItemName", itemForm.getName());
        model.addAttribute("createdStudyTime", parsedStudyTime);

        return "skill-new";
    }

     // 5. 項目の削除処理（物理削除）
    @PostMapping("/skill-delete")
    public String deleteSkillItem(
        @RequestParam("id") Long id,
        @RequestParam("month") String month,
        RedirectAttributes redirectAttributes
    ) {
        Item item = itemRepository.findById(id).orElse(null);

        if (item != null) {
            String deletedName = item.getName();
            itemRepository.delete(item); // DBから物理削除

            redirectAttributes.addFlashAttribute("isDeleted", true);
            redirectAttributes.addFlashAttribute("deletedItemName", deletedName);
        }

        return "redirect:/skill-edit?month=" + month;
    }
}