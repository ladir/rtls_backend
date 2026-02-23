package com.rtls.dto;

import java.util.*;

public class PathResult {
	public String plant;
	public String wc;
	public String prod;

	public double distance;         // meters
	public List<String> pathIds = new ArrayList<>();
	public String endId;

	public List<double[]> polyline = new ArrayList<>(); // [x,y] factory units

	public List<PickRow> picks = new ArrayList<>();
	public List<ShortageRow> shortages = new ArrayList<>();
	public String note = "";
}
