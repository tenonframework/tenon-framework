package com.example.bench.realworld.tenon.mapper;

import com.example.bench.realworld.tenon.model.OrderModels.BatchOrder;
import com.example.bench.realworld.tenon.model.OrderModels.OrderJoinRow;
import com.example.bench.realworld.tenon.model.OrderModels.StoredItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * MyBatis mapper for the benchmark order schema. SQL lives in {@code mapper/BenchMapper.xml}.
 *
 * @author Tang
 */
public interface BenchMapper {

    List<OrderJoinRow> findJoinRange(@Param("from") long from, @Param("to") long to);

    List<OrderJoinRow> findJoinById(@Param("id") long id);

    int deleteItemsByOrderIds(@Param("orderIds") List<Long> orderIds);

    int deleteOrdersByIds(@Param("orderIds") List<Long> orderIds);

    int insertOrders(@Param("orders") List<BatchOrder> orders);

    int insertItems(@Param("items") List<StoredItem> items);
}
