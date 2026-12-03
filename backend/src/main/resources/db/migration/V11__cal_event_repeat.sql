alter table cal_event
    add column repeat_kind varchar(10) not null default 'none'
        check (repeat_kind in ('none', 'daily', 'weekly', 'monthly'));
