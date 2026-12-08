-- How well each word is remembered, from typing it back. `streak` is the number of days in a row it was typed right.
alter table eng_card add column streak int not null default 0;
alter table eng_card add column right_count int not null default 0;
alter table eng_card add column wrong_count int not null default 0;
alter table eng_card add column answered_at timestamptz;
