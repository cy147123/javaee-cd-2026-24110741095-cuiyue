package com.nfmall.controller.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nfmall.common.constant.ResultCode;
import com.nfmall.common.exception.BizException;
import com.nfmall.common.result.Result;
import com.nfmall.common.utils.UserContext;
import com.nfmall.model.vo.UserVO;
import com.nfmall.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;

import javax.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台 - 用户管理
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
@Validated
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;

    /** 用户分页 */
    @GetMapping
    public Result<IPage<UserVO>> page(@RequestParam(defaultValue = "1") @Min(value = 1, message = "页码至少为1") long page,
                                      @RequestParam(defaultValue = "10") @Min(value = 1, message = "每页条数至少为1") long size) {
        return Result.success(userService.page(page, size));
    }

    /** 启用/禁用用户 */
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (id.equals(UserContext.requireUserId()) && (status == null || status == 0)) {
            throw new BizException(ResultCode.PARAM_ERROR.getCode(), "不能禁用当前登录的管理员账号");
        }
        userService.changeStatus(id, status);
        return Result.success();
    }
}
