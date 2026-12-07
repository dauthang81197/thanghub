package com.thanghub.expense;

import static com.thanghub.core.assistant.AssistantTool.param;

import com.thanghub.core.assistant.AssistantModule;
import com.thanghub.core.assistant.AssistantTool;
import com.thanghub.core.assistant.Preview;
import com.thanghub.core.assistant.ToolInput;
import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The expense module's tools. Every rule stays in the services; this only names things and describes changes. */
@Component
class ExpenseAssistant implements AssistantModule {
    private static final int FOUND = 50;
    private static final String KINDS_HINT = "expense (chi), income (thu), saving (gửi tiết kiệm) hoặc withdraw (rút)";

    private final ExpenseService expenses;
    private final BudgetService budgets;
    private final GoalService goals;
    private final CategoryService categories;
    private final PlanService plans;

    ExpenseAssistant(ExpenseService expenses, BudgetService budgets, GoalService goals, CategoryService categories,
            PlanService plans) {
        this.expenses = expenses;
        this.budgets = budgets;
        this.goals = goals;
        this.categories = categories;
        this.plans = plans;
    }

    @Override
    public String context() {
        String names = categories.list().stream().filter(c -> !c.isArchived()).map(Category::getName)
                .collect(Collectors.joining("; "));
        return """
                Chi tiêu:
                - amount là tiền VND viết bằng chữ số, không dấu phân cách: "45k" là "45000", "1tr2" là "1200000".
                  Không đoán số tiền; tiền không phải VND thì không ghi.
                - Một hóa đơn là đúng một khoản chi: số tiền là tổng phải thanh toán, ngày là ngày trên hóa đơn, ghi chú
                  là tên quán hoặc cửa hàng.
                - Chuyển tiền vào tiết kiệm là kind "saving", rút từ tiết kiệm ra là "withdraw" (số tiền luôn dương, danh
                  mục "Tiết kiệm" nếu không nói khác). Hai loại này không tính vào thu hay chi.
                - Hỏi nên tiêu bao nhiêu, còn bao nhiêu tiền, có đủ mua món gì, hay về kế hoạch tiết kiệm: gọi
                  plan_overview trước và dùng đúng số app đã tính. Tư vấn ngắn gọn, nêu số cụ thể.
                """ + "- Danh mục đang dùng: " + (names.isEmpty() ? "(chưa có)" : names)
                + ". Ghi khoản thì dùng đúng tên có sẵn nếu hợp, không thì đặt tên mới ngắn gọn.";
    }

    @Override
    public String queryViews() {
        return """
                ai.expense_entries(id, kind 'expense'|'income'|'saving' (gửi tiết kiệm)|'withdraw' (rút tiết kiệm), amount, currency, occurred_on, category, note, created_at)
                ai.categories(id, name, archived)
                ai.expense_budgets(id, category null = cả tháng, effective_from, amount null = đã bỏ)
                ai.expense_income_targets(effective_from, amount null = đã bỏ)
                ai.expense_goals(id, name, target, deadline, created_at)
                ai.expense_goal_deposits(id, goal_id, goal, amount, created_at)""";
    }

    @Override
    public List<AssistantTool> tools() {
        List<AssistantTool> tools = new ArrayList<>();
        tools.add(new AssistantTool.Read("search_entries",
                "Tìm khoản thu chi và tiết kiệm, trả về mã, tổng số khoản khớp và tổng tiền. Không nói ngày nào thì tìm từ 90 ngày trước.",
                List.of(param("from", "Từ ngày YYYY-MM-DD"), param("to", "Đến ngày YYYY-MM-DD"),
                        param("kind", "expense, income, saving hoặc withdraw"), param("category", "Tên danh mục"),
                        param("text", "Chữ có trong ghi chú")),
                this::search));
        tools.add(new AssistantTool.Read("month_overview",
                "Tổng thu, chi, chênh lệch, tiết kiệm, theo danh mục, ngân sách và mục tiêu thu nhập của một tháng, đúng như dashboard.",
                List.of(param("month", "YYYY-MM, bỏ trống là tháng này")), this::overview));
        tools.add(new AssistantTool.Read("plan_overview",
                "Số dư hiện tại và kế hoạch tiết kiệm: giả định (lương, ngày lương, mức chi mỗi ngày, khoản phải trả, quy tắc), mức nên tiêu hôm nay và đến ngày lương, dự báo, quỹ dự phòng. Trống nếu chưa lập kế hoạch.",
                List.of(), in -> planData()));
        tools.add(new AssistantTool.Read("list_categories", "Mọi danh mục, kể cả đã lưu trữ.", List.of(),
                in -> categories.list().stream()
                        .map(c -> Map.of("name", c.getName(), "archived", c.isArchived())).toList()));
        tools.add(new AssistantTool.Read("list_goals", "Mục tiêu tiết kiệm, tiến độ và các khoản đã dành kèm mã.",
                List.of(), in -> goals.list().stream().map(ExpenseAssistant::goalData).toList()));

        List<AssistantTool.Param> entryFields = List.of(param("kind", KINDS_HINT),
                param("amount", "Số tiền VND, chỉ chữ số"), param("date", "YYYY-MM-DD, bỏ trống là hôm nay"),
                param("category", "Tên danh mục"), param("note", "Ghi chú ngắn"));
        tools.add(new AssistantTool.Write("add_entry", "Đề xuất ghi một khoản mới.",
                List.of(param("kind*", KINDS_HINT), param("amount*", "Số tiền VND, chỉ chữ số"),
                        param("date", "YYYY-MM-DD, bỏ trống là hôm nay"), param("category*", "Tên danh mục"),
                        param("note", "Ghi chú ngắn")),
                this::previewAdd, this::add));
        List<AssistantTool.Param> update = new ArrayList<>(List.of(param("entry_id*", "Mã khoản từ search_entries")));
        update.addAll(entryFields);
        tools.add(new AssistantTool.Write("update_entry", "Đề xuất sửa một khoản; chỉ gửi trường cần đổi.", update,
                this::previewUpdate, this::update));
        tools.add(new AssistantTool.Write("delete_entry", "Đề xuất xóa một khoản.",
                List.of(param("entry_id*", "Mã khoản từ search_entries")), this::previewDelete,
                in -> expenses.delete(in.id("entry_id"))));

        tools.add(new AssistantTool.Write("create_category", "Đề xuất tạo danh mục.", List.of(param("name*", "Tên")),
                in -> new Preview("Tạo danh mục", List.of(line("Tên", null, in.require("name"))), ""),
                in -> categories.create(in.require("name"))));
        tools.add(new AssistantTool.Write("rename_category", "Đề xuất đổi tên danh mục.",
                List.of(param("category*", "Tên hiện tại"), param("new_name*", "Tên mới")),
                in -> {
                    Category c = category(in.require("category"));
                    return new Preview("Đổi tên danh mục", List.of(line("Tên", c.getName(), in.require("new_name"))),
                            snapshot(c));
                },
                in -> categories.rename(category(in.require("category")).getId(), in.require("new_name"))));
        tools.add(archive("archive_category", "Lưu trữ danh mục", true));
        tools.add(archive("unarchive_category", "Bỏ lưu trữ danh mục", false));

        tools.add(new AssistantTool.Write("set_budget",
                "Đề xuất đặt hoặc bỏ ngân sách chi, hiệu lực từ tháng nêu trở đi.",
                List.of(param("month", "YYYY-MM, bỏ trống là tháng này"),
                        param("category", "Tên danh mục, bỏ trống là cả tháng"),
                        param("amount", "Số tiền VND chỉ chữ số, bỏ trống là bỏ ngân sách")),
                this::previewBudget, this::setBudget));
        tools.add(new AssistantTool.Write("set_income_target",
                "Đề xuất đặt hoặc bỏ mục tiêu thu nhập tháng, hiệu lực từ tháng nêu trở đi.",
                List.of(param("month", "YYYY-MM, bỏ trống là tháng này"),
                        param("amount", "Số tiền VND chỉ chữ số, bỏ trống là bỏ mục tiêu")),
                this::previewIncome, in -> {
                    if (in.text("amount") == null) {
                        budgets.clearIncome(in.text("month"));
                    } else {
                        budgets.setIncome(in.text("month"), in.dong("amount"));
                    }
                }));

        tools.add(new AssistantTool.Write("create_goal", "Đề xuất tạo mục tiêu tiết kiệm.",
                List.of(param("name*", "Tên"), param("target*", "Số tiền đích, chỉ chữ số"),
                        param("deadline", "Hạn YYYY-MM-DD")),
                in -> new Preview("Tạo mục tiêu", List.of(line("Tên", null, in.require("name")),
                        line("Đích", null, money(in.dong("target"))), line("Hạn", null, shown(in.text("deadline")))), ""),
                in -> goals.create(new GoalService.Draft(in.require("name"), in.dong("target"), in.text("deadline")))));
        tools.add(new AssistantTool.Write("update_goal", "Đề xuất sửa mục tiêu; chỉ gửi trường cần đổi.",
                List.of(param("goal_id*", "Mã từ list_goals"), param("name", "Tên mới"),
                        param("target", "Số tiền đích mới, chỉ chữ số"),
                        param("deadline", "Hạn mới YYYY-MM-DD, hoặc none để bỏ hạn")),
                this::previewGoal, this::updateGoal));
        tools.add(new AssistantTool.Write("delete_goal", "Đề xuất xóa mục tiêu cùng mọi khoản đã dành của nó.",
                List.of(param("goal_id*", "Mã từ list_goals")),
                in -> {
                    GoalService.Progress p = goals.get(in.id("goal_id"));
                    return new Preview("Xóa mục tiêu và tiền đã dành", List.of(
                            line("Tên", p.goal().getName(), null), line("Đã dành", money(p.saved()), null)),
                            snapshot(p));
                },
                in -> goals.delete(in.id("goal_id"))));
        tools.add(new AssistantTool.Write("add_deposit", "Đề xuất ghi thêm tiền đã dành cho một mục tiêu.",
                List.of(param("goal_id*", "Mã từ list_goals"), param("amount*", "Số tiền, chỉ chữ số")),
                in -> {
                    GoalService.Progress p = goals.get(in.id("goal_id"));
                    return new Preview("Thêm tiền đã dành", List.of(line("Mục tiêu", null, p.goal().getName()),
                            line("Số tiền", null, money(in.dong("amount")))), snapshot(p));
                },
                in -> goals.addDeposit(in.id("goal_id"), in.dong("amount"))));
        tools.add(new AssistantTool.Write("change_deposit", "Đề xuất sửa một khoản đã dành.",
                List.of(param("goal_id*", "Mã mục tiêu"), param("deposit_id*", "Mã khoản đã dành"),
                        param("amount*", "Số tiền mới, chỉ chữ số")),
                in -> previewDeposit(in, "Sửa tiền đã dành", money(in.dong("amount"))),
                in -> goals.updateDeposit(in.id("goal_id"), in.id("deposit_id"), in.dong("amount"))));
        tools.add(new AssistantTool.Write("delete_deposit", "Đề xuất xóa một khoản đã dành.",
                List.of(param("goal_id*", "Mã mục tiêu"), param("deposit_id*", "Mã khoản đã dành")),
                in -> previewDeposit(in, "Xóa tiền đã dành", null),
                in -> goals.deleteDeposit(in.id("goal_id"), in.id("deposit_id"))));
        return tools;
    }

    private Object search(ToolInput in) {
        // The 90-day window is only for a search with no dates at all: "before March" reaches back as far as there is.
        LocalDate from = date(in, "from", in.text("to") == null ? expenses.today().minusDays(90) : LocalDate.of(1900, 1, 1));
        LocalDate to = date(in, "to", LocalDate.of(9999, 12, 31));
        Map<UUID, String> names = names();
        String wanted = lower(in.text("category"));
        String text = lower(in.text("text"));
        List<ExpenseEntry> found = expenses.between(from, to).stream()
                .filter(e -> in.text("kind") == null || e.getKind().equals(in.text("kind")))
                .filter(e -> wanted.isEmpty() || lower(names.get(e.getCategoryId())).equals(wanted))
                .filter(e -> text.isEmpty() || lower(e.getNote()).contains(text))
                .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", found.size());
        result.put("totalExpense", total(found, "expense"));
        result.put("totalIncome", total(found, "income"));
        result.put("totalSaved", total(found, "saving"));
        result.put("totalWithdrawn", total(found, "withdraw"));
        result.put("entries", found.stream().limit(FOUND).map(e -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("entry_id", e.getId());
            row.put("kind", e.getKind());
            row.put("amount", e.getAmount().toPlainString());
            row.put("date", e.getOccurredOn().toString());
            row.put("category", names.get(e.getCategoryId()));
            row.put("note", e.getNote());
            return row;
        }).toList());
        return result;
    }

    private Object overview(ToolInput in) {
        ExpenseService.Summary s = expenses.summarize(in.text("month"));
        BudgetService.View b = budgets.view(s.month().toString());
        Map<UUID, String> names = names();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", s.month().toString());
        result.put("totalIncome", s.totalIncome());
        result.put("totalExpense", s.totalExpense());
        result.put("balance", s.balance());
        result.put("totalSaved", s.totalSaved());
        result.put("totalWithdrawn", s.totalWithdrawn());
        result.put("netSaving", s.netSaving());
        result.put("savingRate", s.savingRate());
        result.put("expenseByCategory", byName(s.expenseByCategory(), names));
        result.put("incomeByCategory", byName(s.incomeByCategory(), names));
        result.put("totalBudget", b.total());
        result.put("categoryBudgets", b.categories());
        result.put("incomeTarget", b.income());
        result.put("forecast", b.forecast());
        return result;
    }

    /** The same figures the page shows. */
    private Object planData() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("balance", plans.balance().map(PlanController::balanceView).orElse(null));
        plans.view().map(PlanController::response).ifPresent(r -> {
            result.put("plan", r.plan());
            result.put("overview", r.overview());
        });
        return result;
    }

    private Preview previewAdd(ToolInput in) {
        in.defaultTo("date", expenses.today().toString());
        String category = in.require("category");
        return new Preview("Ghi khoản mới", List.of(
                line("Loại", null, kind(in.require("kind"))),
                line("Số tiền", null, money(in.dong("amount"))),
                line("Ngày", null, shown(in.text("date"))),
                line("Danh mục", null, destination(category)),
                line("Ghi chú", null, in.text("note"))), destinationState(category));
    }

    private void add(ToolInput in) {
        expenses.create(new ExpenseService.Draft(in.require("kind"), in.dong("amount"), in.text("date"),
                categoryFor(in.require("category")).getId().toString(), in.text("note")));
    }

    private Preview previewUpdate(ToolInput in) {
        ExpenseEntry e = expenses.get(in.id("entry_id"));
        String current = categoryName(e.getCategoryId());
        List<Preview.Line> lines = new ArrayList<>();
        lines.add(changed("Loại", kind(e.getKind()), in.text("kind") == null ? null : kind(in.text("kind"))));
        lines.add(changed("Số tiền", money(e.getAmount()), in.text("amount") == null ? null : money(in.dong("amount"))));
        lines.add(changed("Ngày", shown(e.getOccurredOn().toString()),
                in.text("date") == null ? null : shown(in.text("date"))));
        lines.add(changed("Danh mục", current, in.text("category") == null ? null : destination(in.text("category"))));
        lines.add(changed("Ghi chú", e.getNote(), in.has("note") ? Objects.toString(in.text("note"), "") : null));
        String target = snapshot(e) + (in.text("category") == null ? "" : "|" + destinationState(in.text("category")));
        return new Preview("Sửa khoản", lines, target);
    }

    private void update(ToolInput in) {
        ExpenseEntry e = expenses.get(in.id("entry_id"));
        UUID category = in.text("category") == null ? e.getCategoryId() : categoryFor(in.text("category")).getId();
        expenses.update(e.getId(), new ExpenseService.Draft(
                in.text("kind") == null ? e.getKind() : in.text("kind"),
                in.text("amount") == null ? e.getAmount().toPlainString() : in.dong("amount"),
                in.text("date") == null ? e.getOccurredOn().toString() : in.text("date"),
                category.toString(),
                in.has("note") ? in.text("note") : e.getNote()));
    }

    private Preview previewDelete(ToolInput in) {
        ExpenseEntry e = expenses.get(in.id("entry_id"));
        return new Preview("Xóa khoản", List.of(
                line("Loại", kind(e.getKind()), null),
                line("Số tiền", money(e.getAmount()), null),
                line("Ngày", shown(e.getOccurredOn().toString()), null),
                line("Danh mục", categoryName(e.getCategoryId()), null),
                line("Ghi chú", e.getNote(), null)), snapshot(e));
    }

    private AssistantTool archive(String name, String title, boolean archived) {
        return new AssistantTool.Write(name, "Đề xuất: " + title + ".", List.of(param("category*", "Tên danh mục")),
                in -> {
                    Category c = category(in.require("category"));
                    return new Preview(title, List.of(line("Danh mục", null, c.getName())), snapshot(c));
                },
                in -> categories.setArchived(category(in.require("category")).getId(), archived));
    }

    private Preview previewBudget(ToolInput in) {
        in.defaultTo("month", expenses.today().toString().substring(0, 7));
        BudgetService.View view = budgets.view(in.text("month"));
        Category c = in.text("category") == null ? null : category(in.text("category"));
        BudgetService.Usage current = c == null ? view.total()
                : view.categories().stream().filter(u -> u.categoryId().equals(c.getId())).findFirst().orElse(null);
        String before = current == null ? "(chưa đặt)" : money(current.amount());
        String after = in.text("amount") == null ? "(bỏ)" : money(in.dong("amount"));
        return new Preview("Ngân sách từ tháng " + view.month(),
                List.of(line(c == null ? "Cả tháng" : c.getName(), before, after)), before);
    }

    private void setBudget(ToolInput in) {
        UUID category = in.text("category") == null ? null : category(in.text("category")).getId();
        if (in.text("amount") == null) {
            budgets.clear(in.text("month"), category);
        } else {
            budgets.set(in.text("month"), category, in.dong("amount"));
        }
    }

    private Preview previewIncome(ToolInput in) {
        in.defaultTo("month", expenses.today().toString().substring(0, 7));
        BudgetService.View view = budgets.view(in.text("month"));
        String before = view.income() == null ? "(chưa đặt)" : money(view.income().amount());
        String after = in.text("amount") == null ? "(bỏ)" : money(in.dong("amount"));
        return new Preview("Mục tiêu thu nhập từ tháng " + view.month(), List.of(line("Thu nhập", before, after)),
                before);
    }

    private Preview previewGoal(ToolInput in) {
        GoalService.Progress p = goals.get(in.id("goal_id"));
        Goal g = p.goal();
        String before = shown(Objects.toString(g.getDeadline(), null));
        String after = in.text("deadline") == null ? before
                : "none".equals(in.text("deadline")) ? "(không hạn)" : shown(in.text("deadline"));
        return new Preview("Sửa mục tiêu", List.of(
                changed("Tên", g.getName(), in.text("name")),
                changed("Đích", money(g.getTarget()), in.text("target") == null ? null : money(in.dong("target"))),
                new Preview.Line("Hạn", before, after)), snapshot(p));
    }

    private void updateGoal(ToolInput in) {
        Goal g = goals.get(in.id("goal_id")).goal();
        String deadline = in.text("deadline") == null ? Objects.toString(g.getDeadline(), null)
                : "none".equals(in.text("deadline")) ? null : in.text("deadline");
        goals.update(g.getId(), new GoalService.Draft(
                in.text("name") == null ? g.getName() : in.text("name"),
                in.text("target") == null ? g.getTarget().toPlainString() : in.dong("target"),
                deadline));
    }

    private Preview previewDeposit(ToolInput in, String title, String after) {
        GoalService.Progress p = goals.get(in.id("goal_id"));
        UUID id = in.id("deposit_id");
        GoalService.DepositRow row = p.deposits().stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> ApiProblem.notFound("Khoản đã dành không còn tồn tại"));
        return new Preview(title, List.of(line("Mục tiêu", null, p.goal().getName()),
                line("Số tiền", money(row.amount()), after)), snapshot(p));
    }

    private static Map<String, Object> goalData(GoalService.Progress p) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("goal_id", p.goal().getId());
        data.put("name", p.goal().getName());
        data.put("target", p.goal().getTarget());
        data.put("deadline", Objects.toString(p.goal().getDeadline(), null));
        data.put("saved", p.saved());
        data.put("percent", p.percent());
        data.put("deposits", p.deposits().stream().map(d -> Map.of("deposit_id", d.id(), "amount", d.amount(),
                "recorded", d.createdAt().toString())).toList());
        return data;
    }

    private Category find(String name) {
        return categories.list().stream().filter(c -> lower(c.getName()).equals(lower(name))).findFirst().orElse(null);
    }

    private Category category(String name) {
        Category c = find(name);
        if (c == null) {
            throw ApiProblem.badRequest("category", "Không có danh mục \"" + name + "\"");
        }
        return c;
    }

    /** How a card names the category an entry will go to, saying so when confirming would create it. */
    private String destination(String name) {
        Category c = find(name);
        return c == null ? name + " (mới)" : c.getName();
    }

    /** Part of a card's snapshot: renaming or creating the destination after the preview makes the card stale. */
    private String destinationState(String name) {
        Category c = find(name);
        return c == null ? "new" : snapshot(c);
    }

    /** The category an entry is filed under, created if there is none by that name. */
    private Category categoryFor(String name) {
        Category c = find(name);
        return c == null ? categories.create(name) : c;
    }

    private Map<UUID, String> names() {
        return categories.list().stream().collect(Collectors.toMap(Category::getId, Category::getName));
    }

    private String categoryName(UUID id) {
        return categories.find(id).map(Category::getName).orElse("");
    }

    private String snapshot(ExpenseEntry e) {
        return String.join("|", e.getKind(), e.getAmount().toPlainString(), e.getOccurredOn().toString(),
                categoryName(e.getCategoryId()), Objects.toString(e.getNote(), ""));
    }

    private static String snapshot(Category c) {
        return c.getName() + "|" + c.isArchived();
    }

    private static String snapshot(GoalService.Progress p) {
        return String.join("|", p.goal().getName(), p.goal().getTarget().toPlainString(),
                Objects.toString(p.goal().getDeadline(), ""), p.saved().toPlainString(),
                String.valueOf(p.deposits().size()));
    }

    private static Map<String, BigDecimal> byName(List<ExpenseService.CategoryTotal> totals, Map<UUID, String> names) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        totals.forEach(t -> result.put(names.getOrDefault(t.categoryId(), ""), t.total()));
        return result;
    }

    private static BigDecimal total(List<ExpenseEntry> entries, String kind) {
        return entries.stream().filter(e -> e.getKind().equals(kind)).map(ExpenseEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static LocalDate date(ToolInput in, String name, LocalDate otherwise) {
        try {
            return in.text(name) == null ? otherwise : LocalDate.parse(in.text(name));
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest(name, "Ngày phải có dạng YYYY-MM-DD");
        }
    }

    private static Preview.Line line(String label, String before, String after) {
        return new Preview.Line(label, before, after);
    }

    /** A field of an edit: {@code after} null means it stays, shown as the same on both sides. */
    private static Preview.Line changed(String label, String before, String after) {
        return new Preview.Line(label, before, after == null ? before : after);
    }

    private static String kind(String kind) {
        return switch (kind) {
            case "expense" -> "Chi";
            case "income" -> "Thu";
            case "saving" -> "Gửi tiết kiệm";
            case "withdraw" -> "Rút tiết kiệm";
            default -> throw ApiProblem.badRequest("kind",
                    "Loại phải là \"expense\" (chi), \"income\" (thu), \"saving\" (gửi) hoặc \"withdraw\" (rút)");
        };
    }

    private static String money(String digits) {
        return money(new BigDecimal(digits));
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(amount) + " ₫";
    }

    private static String shown(String iso) {
        if (iso == null) {
            return null;
        }
        try {
            return LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("date", "Ngày phải có dạng YYYY-MM-DD");
        }
    }

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
