-- What analysis queries may read of the tasks: values by name, times as Vietnam local only.
create view ai.tasks as
select t.id, t.title, t.description, s.name as status, s.done, p.name as priority, e.name as effort, y.name as type,
       (select string_agg(o.name, ', ' order by lower(o.name))
          from public.task_item_tag g join public.task_option o on o.id = g.option_id
         where g.task_id = t.id) as tags,
       (t.start_at at time zone 'Asia/Ho_Chi_Minh')::date as start_date_vietnam,
       case when t.start_has_time then (t.start_at at time zone 'Asia/Ho_Chi_Minh')::time end as start_time_vietnam,
       (t.due_at at time zone 'Asia/Ho_Chi_Minh')::date as due_date_vietnam,
       case when t.due_has_time then (t.due_at at time zone 'Asia/Ho_Chi_Minh')::time end as due_time_vietnam,
       t.created_at at time zone 'Asia/Ho_Chi_Minh' as created_at_vietnam
from public.task_item t
join public.task_option s on s.id = t.status_id
left join public.task_option p on p.id = t.priority_id
left join public.task_option e on e.id = t.effort_id
left join public.task_option y on y.id = t.type_id;

create view ai.task_values as
select v.task_id, c.name as column_name, c.kind,
       case c.kind
           when 'checkbox' then 'true'
           when 'number' then trim_scale(v.number_value)::text
           when 'date' then to_char(v.at_value at time zone 'Asia/Ho_Chi_Minh',
                                    case when v.has_time then 'YYYY-MM-DD HH24:MI' else 'YYYY-MM-DD' end)
           else v.text_value
       end as value,
       v.number_value
from public.task_value v join public.task_column c on c.id = v.column_id
union all
select v.task_id, c.name, c.kind, o.name, null
from public.task_value_choice v
join public.task_column c on c.id = v.column_id
join public.task_option o on o.id = v.option_id;

create view ai.task_creations as
select task_id, created_at at time zone 'Asia/Ho_Chi_Minh' as created_at_vietnam
from public.task_creation;

grant select on ai.tasks, ai.task_values, ai.task_creations to thanghub_ro;
