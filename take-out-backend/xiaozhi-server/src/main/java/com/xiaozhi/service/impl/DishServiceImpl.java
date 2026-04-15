package com.xiaozhi.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.xiaozhi.constant.MessageConstant;
import com.xiaozhi.constant.StatusConstant;
import com.xiaozhi.dto.DishDTO;
import com.xiaozhi.dto.DishPageQueryDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.entity.DishFlavor;
import com.xiaozhi.exception.DeletionNotAllowedException;
import com.xiaozhi.exception.SetDishEnableFailedException;
import com.xiaozhi.mapper.DishFlavorMapper;
import com.xiaozhi.mapper.DishMapper;
import com.xiaozhi.mapper.SetmealDishMapper;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.service.DishService;
import com.xiaozhi.vo.DishVO;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class DishServiceImpl implements DishService {

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private DishFlavorMapper dishFlavorMapper;

    @Autowired
    private SetmealDishMapper setmealDishMapper;

    @Override
    @Transactional
    public void saveWithFlavor(DishDTO dishDTO) {
        log.info("新增菜品，{}", dishDTO);
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.insert(dish);
        // 获取insert语句生成的主键值
        Long dishId = dish.getId();
        // 新增菜品口味
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {
            flavors.forEach(flavor -> {
                flavor.setDishId(dishId);
            });
            // 向口味表插入n条数据
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    @Override
    public PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO) {
        PageHelper.startPage(dishPageQueryDTO.getPage(), dishPageQueryDTO.getPageSize());
        Page<DishVO> page = dishMapper.selectList(dishPageQueryDTO);
        return new PageResult(page.getTotal(), page.getResult());
    }

    @Override
    @Transactional
    public void delete(List<Long> ids) {
        for (Long id : ids) {
            Dish dish = dishMapper.selectById(id);
            if (dish == null) throw new com.xiaozhi.exception.BaseException(
                "菜品不存在或不属于当前店铺"
            );
            // 起售中的菜品不能删除。
            if (dish.getStatus() == StatusConstant.ENABLE) {
                throw new DeletionNotAllowedException(MessageConstant.SETMEAL_ON_SALE);
            }
        }
        // 被套餐关联的菜品不能删除。
        List<Long> setmealIds = setmealDishMapper.getSetmealIdsByDishIds(ids);
        if (setmealIds != null && setmealIds.size() > 0) {
            throw new DeletionNotAllowedException(MessageConstant.CATEGORY_BE_RELATED_BY_SETMEAL);
        }

        // 删除菜品记录
        dishMapper.deleteDishByDishIds(ids);
        // 删除菜品关联的口味数据
        dishFlavorMapper.deleteFlavorByDishIds(ids);
    }

    @Override
    public DishVO getByIdWithFlavor(Long id) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) throw new com.xiaozhi.exception.BaseException(
            "菜品不存在或不属于当前店铺"
        );
        DishVO dishVO = new DishVO();
        BeanUtils.copyProperties(dish, dishVO);
        // 根据菜品id查询菜品关联的口味数据
        List<DishFlavor> flavors = dishFlavorMapper.selectByDishId(id);
        dishVO.setFlavors(flavors);
        return dishVO;
    }

    @Override
    @Transactional
    public void updateWithFlavor(DishDTO dishDTO) {
        log.info("更新菜品，{}", dishDTO);
        // 更新菜品
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.update(dish);
        // 更新菜品口味
        dishFlavorMapper.deleteFlavorByDishId(dish.getId()); //通过菜品id删除菜品关联的口味数据

        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {
            flavors.forEach(flavor -> {
                flavor.setDishId(dish.getId());
            });
            // 向口味表插入n条数据
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    /**
     * 条件查询菜品和口味
     */
    @Override
    public List<DishVO> listWithFlavor(Dish dish) {
        List<Dish> dishList = dishMapper.list(dish);

        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish d : dishList) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d, dishVO);

            // 根据菜品id查询对应的口味
            List<DishFlavor> flavors = dishFlavorMapper.selectByDishId(d.getId());

            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }

        return dishVOList;
    }

    // 菜品起售停售
    @Override
    public void startOrStop(Integer status, Long id) {
        // 根据菜品id查询菜品数据
        Dish dish = dishMapper.selectById(id);
        // 拒绝重复设置相同的起售或停售状态。
        if (dish.getStatus() == status && status == StatusConstant.ENABLE) {
            throw new SetDishEnableFailedException(MessageConstant.DISH_ENABLE_FAILED);
        } else if (dish.getStatus() == status && status == StatusConstant.DISABLE) {
            throw new SetDishEnableFailedException(MessageConstant.DISH_DISABLE_FAILED);
        }
        // 更新菜品状态
        dish.setStatus(status);
        dishMapper.update(dish);
    }
}
