-- V4: remember where the profile image lives in the image host
ALTER TABLE users ADD COLUMN profile_image_storage_key VARCHAR(500);