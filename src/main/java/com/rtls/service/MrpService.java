package com.rtls.service;

import com.rtls.config.AppProps;
import com.rtls.dto.MrpResponse;
import com.rtls.dto.MrpResponse.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MrpService {

	private final AppProps props;
	private final ImageGridService grid;
	private final AStarService astar;
	private final JdbcTemplate jdbc;

	public MrpService(AppProps props, ImageGridService grid, AStarService astar, JdbcTemplate jdbc) {
		this.props = props;
		this.grid = grid;
		this.astar = astar;
		this.jdbc = jdbc;
	}

	private double scaleXM() { return props.getRealWidthM() / (double) props.getFactoryWidth(); }
	private double scaleYM() { return props.getRealHeightM() / (double) props.getFactoryHeight(); }

	private double distUnitsToM(double dxUnits, double dyUnits) {
		return Math.hypot(dxUnits * scaleXM(), dyUnits * scaleYM());
	}

	private double dbToFactoryY(double dbY) {
		// dbYIsBottomLeft=true면 그대로, false면 뒤집음
		return props.isDbYIsBottomLeft() ? dbY : (props.getFactoryHeight() - dbY);
	}

	// ---------- DB loaders ----------
	private List<Map<String, Object>> loadPlan(LocalDateTime s, LocalDateTime e) {
		return jdbc.queryForList("""
			SELECT PLANT_CODE, WC_CODE, PROD_CODE, SUM(PLAN_QTY) AS plan_qty
			FROM TBL_PROD_PLAN
			WHERE PLAN_DATE BETWEEN ? AND ?
			GROUP BY PLANT_CODE, WC_CODE, PROD_CODE
		""", Timestamp.valueOf(s), Timestamp.valueOf(e));
	}

	private List<Map<String, Object>> loadBom() {
		return jdbc.queryForList("SELECT CarModel, PartCode, QtyPerCar FROM TBL_STD_BOM");
	}

	private List<Map<String, Object>> loadInventory() {
		return jdbc.queryForList("SELECT PartCode, LocationID, StockQty FROM TBL_STD_WAREHOUSE_PART");
	}

	private List<Map<String, Object>> loadLocation() {
		return jdbc.queryForList("SELECT LocationID, LocationName, LocationType, X, Y FROM TBL_STD_LOCATION");
	}

	// ---------- main ----------
	public MrpResponse run(LocalDateTime start, LocalDateTime end) {
		boolean[][] blocked = grid.getBlocked();

		List<Map<String, Object>> plan = loadPlan(start, end);
		List<Map<String, Object>> bom = loadBom();
		List<Map<String, Object>> inv = loadInventory();
		List<Map<String, Object>> loc = loadLocation();

		// loc_map 구성
		Map<String, Loc> locMap = new HashMap<>();
		for (var r : loc) {
			String id = String.valueOf(r.get("LocationID"));
			double x = toDouble(r.get("X"));
			double y = dbToFactoryY(toDouble(r.get("Y")));
			locMap.put(id, new Loc(x, y));
		}

		MrpResponse resp = new MrpResponse();
		resp.setLoc_map(locMap);

		// meta
		Meta meta = new Meta();
		meta.factory_w = props.getFactoryWidth();
		meta.factory_h = props.getFactoryHeight();
		meta.real_w_m = props.getRealWidthM();
		meta.real_h_m = props.getRealHeightM();
		meta.scale_x_m_per_unit = scaleXM();
		meta.scale_y_m_per_unit = scaleYM();
		resp.setMeta(meta);

		if (plan.isEmpty()) {
			resp.setPaths(Collections.emptyList());
			return resp;
		}

		// bom: CarModel -> list(parts)
		Map<String, List<BomRow>> bomMap = new HashMap<>();
		for (var r : bom) {
			String carModel = String.valueOf(r.get("CarModel"));
			String partCode = String.valueOf(r.get("PartCode"));
			double qtyPerCar = toDouble(r.get("QtyPerCar"));
			bomMap.computeIfAbsent(carModel, k -> new ArrayList<>()).add(new BomRow(partCode, qtyPerCar));
		}

		// inventory: PartCode -> rows
		Map<String, List<InvRow>> invMap = new HashMap<>();
		for (var r : inv) {
			String part = String.valueOf(r.get("PartCode"));
			String lid = String.valueOf(r.get("LocationID"));
			double stock = toDouble(r.get("StockQty"));
			invMap.computeIfAbsent(part, k -> new ArrayList<>()).add(new InvRow(part, lid, stock));
		}

		List<PathResult> paths = new ArrayList<>();

		// plan 그룹(plant,wc,prod)
		Map<String, List<Map<String, Object>>> planGroups = plan.stream()
				.collect(Collectors.groupingBy(r ->
						String.valueOf(r.get("PLANT_CODE")) + "||" +
								String.valueOf(r.get("WC_CODE")) + "||" +
								String.valueOf(r.get("PROD_CODE"))
				));

		for (var entry : planGroups.entrySet()) {
			String[] k = entry.getKey().split("\\|\\|");
			String plant = k[0], wc = k[1], prod = k[2];

			double planQty = entry.getValue().stream().mapToDouble(r -> toDouble(r.get("plan_qty"))).sum();

			List<BomRow> parts = bomMap.getOrDefault(prod, Collections.emptyList());
			if (parts.isEmpty()) continue;

			// req parts: PartCode -> req_qty
			Map<String, Double> req = new HashMap<>();
			for (BomRow br : parts) {
				double reqQty = planQty * br.qtyPerCar;
				if (reqQty <= 0) continue;
				req.merge(br.partCode, reqQty, Double::sum);
			}
			if (req.isEmpty()) continue;

			// depot(WC) 위치
			Loc depot = locMap.get(wc);
			double depotX = depot != null ? depot.X : props.getFactoryWidth() / 2.0;
			double depotY = depot != null ? depot.Y : props.getFactoryHeight() / 2.0;

			// allocate picks
			List<PickRow> picks = new ArrayList<>();
			List<ShortageRow> shortages = new ArrayList<>();

			for (var rq : req.entrySet()) {
				String partCode = rq.getKey();
				double need = rq.getValue();

				List<InvRow> invRows = invMap.getOrDefault(partCode, Collections.emptyList()).stream()
						.filter(iv -> locMap.containsKey(iv.locationId))
						.collect(Collectors.toList());

				if (invRows.isEmpty()) {
					// ✅ 재고가 있는 Location 자체가 없거나, loc_map 매핑 불가
					ShortageRow sh = new ShortageRow();
					sh.partCode = partCode;
					sh.locationId = "__NO_INV__"; // ✅ Location 표기용(원하면 ""로)
					sh.shortageQty = need;
					shortages.add(sh);
					continue;
				}

				// depot 거리로 정렬(+ stock desc)
				invRows.sort((a, b) -> {
					double da = distUnitsToM(depotX - locMap.get(a.locationId).X, depotY - locMap.get(a.locationId).Y);
					double db = distUnitsToM(depotX - locMap.get(b.locationId).X, depotY - locMap.get(b.locationId).Y);
					int c = Double.compare(da, db);
					if (c != 0) return c;
					return Double.compare(b.stockQty, a.stockQty);
				});

				// ✅ 부족 발생 시 표시할 대표 Location: "가장 가까운 창고"
				final String shortageLocId = invRows.get(0).locationId;

				double remain = need;
				for (InvRow iv : invRows) {
					if (remain <= 0) break;
					if (iv.stockQty <= 0) continue;

					double take = Math.min(iv.stockQty, remain);

					PickRow pr = new PickRow();
					pr.partCode = partCode;
					pr.locationId = iv.locationId;
					pr.pickQty = take;
					pr.stockQty = iv.stockQty;
					picks.add(pr);

					remain -= take;
				}

				if (remain > 0) {
					ShortageRow sh = new ShortageRow();
					sh.partCode = partCode;
					sh.locationId = shortageLocId; // ✅ 추가
					sh.shortageQty = remain;
					shortages.add(sh);
				}
			}

			// route points: fork + pick locs + end(wc)
			Map<String, Loc> routePts = new LinkedHashMap<>();
			String forkId = "__FORK_START__";
			locMap.putIfAbsent(forkId, new Loc(props.getForkliftStartX(), props.getForkliftStartY()));
			routePts.put(forkId, locMap.get(forkId));

			Set<String> pickLocs = picks.stream()
					.map(p -> p.locationId)
					.collect(Collectors.toCollection(LinkedHashSet::new));
			for (String lid : pickLocs) routePts.put(lid, locMap.get(lid));

			String endId = wc;
			if (!locMap.containsKey(endId)) {
				String virtualEnd = "__WC_END__" + wc;
				locMap.put(virtualEnd, new Loc(depotX, depotY));
				endId = virtualEnd;
			}
			routePts.put(endId, locMap.get(endId));

			PathResult out = new PathResult();
			out.plant = plant;
			out.wc = wc;
			out.prod = prod;
			out.endId = endId;
			out.picks = picks;
			out.shortages = shortages;

			if (routePts.size() < 2) {
				out.distance = 0.0;
				out.note = "피킹할 Location이 없음(재고 0 또는 매핑 불가)";
				paths.add(out);
				continue;
			}

			// pairwise A* (poly+distM)
			List<String> ids = new ArrayList<>(routePts.keySet());
			Map<String, Map<String, AStarService.AStarResult>> cache = new HashMap<>();
			for (String a : ids) cache.put(a, new HashMap<>());

			for (int i = 0; i < ids.size(); i++) {
				for (int j = i + 1; j < ids.size(); j++) {
					String a = ids.get(i), b = ids.get(j);
					Loc pa = routePts.get(a);
					Loc pb = routePts.get(b);
					AStarService.AStarResult r = astar.astar(blocked, new double[]{pa.X, pa.Y}, new double[]{pb.X, pb.Y});
					cache.get(a).put(b, r);

					AStarService.AStarResult rr = new AStarService.AStarResult();
					rr.distM = r.distM;
					rr.polyline = new ArrayList<>(r.polyline);
					Collections.reverse(rr.polyline);
					cache.get(b).put(a, rr);
				}
			}

			// nearest neighbor open route fixed end
			List<String> route = routeNearestNeighborOpenFixedEnd(ids, forkId, endId, cache);

			// two-opt
			route = twoOptImproveOpenFixedEnd(route, cache, 120);

			// total distance + polyline concat
			double totalM = 0.0;
			List<double[]> polyline = new ArrayList<>();

			for (int i = 0; i < route.size() - 1; i++) {
				String a = route.get(i), b = route.get(i + 1);
				AStarService.AStarResult r = cache.getOrDefault(a, Map.of()).get(b);
				if (r == null) continue;
				totalM += r.distM;

				List<double[]> seg = r.polyline;
				if (seg == null || seg.isEmpty()) continue;

				if (!polyline.isEmpty()) seg = seg.subList(1, seg.size());
				polyline.addAll(seg);
			}

			// 첫점 강제(파이썬과 동일)
			if (!polyline.isEmpty()) {
				polyline.set(0, new double[]{props.getForkliftStartX(), props.getForkliftStartY()});
			}

			out.pathIds = route;
			out.polyline = polyline;
			out.distance = totalM;
			out.note = "";

			paths.add(out);
		}

		paths.sort(Comparator.comparingDouble(p -> p.distance));
		resp.setPaths(paths);
		return resp;
	}

	// ---------- route utils ----------
	private List<String> routeNearestNeighborOpenFixedEnd(List<String> ids, String startId, String endId,
														  Map<String, Map<String, AStarService.AStarResult>> cache) {
		if (!ids.contains(startId) || !ids.contains(endId)) return Collections.emptyList();
		List<String> remaining = ids.stream()
				.filter(x -> !x.equals(startId) && !x.equals(endId))
				.collect(Collectors.toList());

		List<String> path = new ArrayList<>();
		path.add(startId);
		String cur = startId;

		while (!remaining.isEmpty()) {
			String best = null;
			double bestD = Double.POSITIVE_INFINITY;
			for (String cand : remaining) {
				double d = getDist(cache, cur, cand);
				if (d < bestD) { bestD = d; best = cand; }
			}
			if (best == null) break;
			path.add(best);
			remaining.remove(best);
			cur = best;
		}

		path.add(endId);
		return path;
	}

	private List<String> twoOptImproveOpenFixedEnd(List<String> path,
												   Map<String, Map<String, AStarService.AStarResult>> cache,
												   int maxIter) {
		if (path.size() < 5) return path;

		List<String> p = new ArrayList<>(path);
		boolean improved = true;
		int it = 0;

		while (improved && it < maxIter) {
			improved = false;
			it++;

			for (int i = 1; i < p.size() - 3; i++) {
				for (int k = i + 1; k < p.size() - 2; k++) {
					String a = p.get(i - 1), b = p.get(i);
					String c = p.get(k), d = p.get(k + 1);

					double old = getDist(cache, a, b) + getDist(cache, c, d);
					double nw  = getDist(cache, a, c) + getDist(cache, b, d);

					if (nw + 1e-9 < old) {
						Collections.reverse(p.subList(i, k + 1));
						improved = true;
					}
				}
			}
		}
		return p;
	}

	private double getDist(Map<String, Map<String, AStarService.AStarResult>> cache, String a, String b) {
		AStarService.AStarResult r = cache.getOrDefault(a, Map.of()).get(b);
		return r == null ? Double.POSITIVE_INFINITY : r.distM;
	}

	private double toDouble(Object v) {
		if (v == null) return 0.0;
		if (v instanceof Number n) return n.doubleValue();
		try { return Double.parseDouble(String.valueOf(v)); }
		catch (Exception e) { return 0.0; }
	}

	// small rows
	private static class BomRow {
		String partCode;
		double qtyPerCar;
		BomRow(String p, double q) { partCode = p; qtyPerCar = q; }
	}

	private static class InvRow {
		String partCode;
		String locationId;
		double stockQty;
		InvRow(String p, String lid, double s) { partCode=p; locationId=lid; stockQty=s; }
	}
}
