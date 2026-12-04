-- Money moved into savings and taken back out. Neither is spending or income, so the totals leave them out.
alter table expense_entry drop constraint expense_entry_kind_check;
alter table expense_entry add constraint expense_entry_kind_check
    check (kind in ('expense', 'income', 'saving', 'withdraw'));
