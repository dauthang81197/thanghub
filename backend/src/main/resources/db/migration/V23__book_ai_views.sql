-- What analysis queries may read of the books. Where a file is stored is not among it.
create view ai.books as
select id, title, author, status, category, note, file_key is not null as has_file, file_name, last_page,
       created_at at time zone 'Asia/Ho_Chi_Minh' as created_at_vietnam
from public.book_book;

grant select on ai.books to thanghub_ro;
