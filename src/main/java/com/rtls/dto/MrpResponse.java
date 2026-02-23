package com.rtls.dto;

import java.util.*;

public class MrpResponse {
	private List<PathResult> paths = new ArrayList<>();
	private Map<String, Loc> loc_map = new HashMap<>();
	private Meta meta = new Meta();

	public List<PathResult> getPaths() { return paths; }
	public void setPaths(List<PathResult> paths) { this.paths = paths; }

	public Map<String, Loc> getLoc_map() { return loc_map; }
	public void setLoc_map(Map<String, Loc> loc_map) { this.loc_map = loc_map; }

	public Meta getMeta() { return meta; }
	public void setMeta(Meta meta) { this.meta = meta; }

	// ---------- inner DTOs ----------
	public static class Loc {
		public double X;
		public double Y;
		public Loc() {}
		public Loc(double x, double y) { this.X = x; this.Y = y; }
	}

	public static class Meta {
		public int factory_w;
		public int factory_h;
		public double real_w_m;
		public double real_h_m;
		public double scale_x_m_per_unit;
		public double scale_y_m_per_unit;
	}

	public static class PathResult {
		public String plant;
		public String wc;
		public String prod;

		public double distance;           // meters
		public List<String> pathIds = new ArrayList<>();
		public String endId;
		public List<double[]> polyline = new ArrayList<>(); // [x,y]

		public List<PickRow> picks = new ArrayList<>();
		public List<ShortageRow> shortages = new ArrayList<>();
		public String note = "";
	}

	public static class PickRow {
		public String partCode;
		public String locationId;
		public double pickQty;
		public double stockQty;
	}

	public static class ShortageRow {
		public String partCode;
		public String locationId;
		public double shortageQty;
	}
}
