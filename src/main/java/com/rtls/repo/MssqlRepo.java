package com.rtls.repo;

import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.time.*;
import java.util.*;

import org.springframework.jdbc.core.JdbcTemplate;

@Repository
public class MssqlRepo {
	private final JdbcTemplate jdbc;

	public MssqlRepo(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<Map<String, Object>> loadPlan(LocalDateTime start, LocalDateTime end) {
		String sql = """
			SELECT PLANT_CODE, WC_CODE, PROD_CODE, SUM(PLAN_QTY) AS plan_qty
			FROM TBL_PROD_PLAN
			WHERE PLAN_DATE BETWEEN ? AND ?
			GROUP BY PLANT_CODE, WC_CODE, PROD_CODE
		""";
		return jdbc.queryForList(sql, Timestamp.valueOf(start), Timestamp.valueOf(end));
	}

	public List<Map<String, Object>> loadBom() {
		return jdbc.queryForList("SELECT CarModel, PartCode, QtyPerCar FROM TBL_STD_BOM");
	}

	public List<Map<String, Object>> loadInventory() {
		return jdbc.queryForList("SELECT PartCode, LocationID, StockQty FROM TBL_STD_WAREHOUSE_PART");
	}

	public List<Map<String, Object>> loadLocation() {
		return jdbc.queryForList("SELECT LocationID, LocationName, LocationType, X, Y FROM TBL_STD_LOCATION");
	}
}
