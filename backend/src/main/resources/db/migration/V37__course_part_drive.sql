-- A part's video can also be a file kept on Google Drive and played in an embedded player.
alter table crs_part add column drive_id varchar(100);
