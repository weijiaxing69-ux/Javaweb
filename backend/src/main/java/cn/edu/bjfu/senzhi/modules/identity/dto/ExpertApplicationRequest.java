package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ExpertApplicationRequest {

    @NotBlank(message = "专业方向不能为空")
    @Size(max = 160, message = "专业方向不能超过160个字符")
    private String direction;

    @Size(max = 2000, message = "个人简介不能超过2000个字符")
    private String biography;

    public ExpertApplicationRequest() {
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public String getBiography() {
        return biography;
    }

    public void setBiography(String biography) {
        this.biography = biography;
    }
}