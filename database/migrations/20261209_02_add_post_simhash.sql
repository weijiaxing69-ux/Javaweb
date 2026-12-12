-- CommunityService.submitPost() stores a SimHash fingerprint on the post.
ALTER TABLE `post`
  ADD COLUMN `simhash` BIGINT NULL COMMENT '正文近似重复检测指纹' AFTER `status`;
