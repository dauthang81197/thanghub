-- A part can also carry a PDF kept on Google Drive, with or without a video and an exercise.
alter table crs_part add column pdf_drive_id varchar(100);
