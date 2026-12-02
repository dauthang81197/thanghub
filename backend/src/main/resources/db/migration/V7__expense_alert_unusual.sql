-- Unusual-spending alerts can be hidden like the budget ones.
alter table expense_alert_dismissal drop constraint expense_alert_dismissal_level_check;
alter table expense_alert_dismissal
    add constraint expense_alert_dismissal_level_check check (level in ('near', 'over', 'unusual'));
