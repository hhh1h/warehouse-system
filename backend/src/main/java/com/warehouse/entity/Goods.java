package com.warehouse.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("`goods`")
public class Goods {
    @TableId(type = IdType.INPUT)
    private Integer id;
    private String name;
    private Integer storage;
    private Integer type;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer count;
    private String remark;
    private String barcode;

    // 非数据库字段，用于列表展示仓库名称
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String storageName;
}
