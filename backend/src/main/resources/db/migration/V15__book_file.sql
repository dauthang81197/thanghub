-- The PDF of a book lives on R2; the row only remembers where, and the page last read.
alter table book_book add column file_key varchar(200);
alter table book_book add column file_name varchar(255);
alter table book_book add column file_size bigint;
alter table book_book add column last_page integer check (last_page >= 1);
