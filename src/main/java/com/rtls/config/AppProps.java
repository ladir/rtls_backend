package com.rtls.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProps {
	private static final Logger log = LoggerFactory.getLogger(AppProps.class);

	private String backgroundImage;
	private String obstacleMaskImage;

	private int factoryWidth;
	private int factoryHeight;

	private double realWidthM;
	private double realHeightM;

	private int marginLeftPx;
	private int marginTopPx;

	private boolean dbYIsBottomLeft;

	private int forkliftStartX;
	private int forkliftStartY;

	private int gridCell;
	private int maskBlockedIfDarkerThan;
	private double maskBlurRadius;
	private int obstacleDilateCells;
	private boolean allowDiagonal;

	// ✅ app.influx.* 매핑용 (application.yml의 app: influx: ...)
	private Influx influx = new Influx();

	public static class Influx {
		private String url;
		private String token;
		private String org;
		private String bucket;
		private String measurement;

		public String getUrl() { return url; }
		public void setUrl(String url) { this.url = url; }

		public String getToken() { return token; }
		public void setToken(String token) { this.token = token; }

		public String getOrg() { return org; }
		public void setOrg(String org) { this.org = org; }

		public String getBucket() { return bucket; }
		public void setBucket(String bucket) { this.bucket = bucket; }

		public String getMeasurement() { return measurement; }
		public void setMeasurement(String measurement) { this.measurement = measurement; }
	}

	public Influx getInflux() { return influx; }
	public void setInflux(Influx influx) { this.influx = influx; }

	@PostConstruct
	public void dump() {
		log.info("========== AppProps Loaded ==========");
		log.info("backgroundImage          = {}", backgroundImage);
		log.info("obstacleMaskImage        = {}", obstacleMaskImage);
		log.info("factoryWidth             = {}", factoryWidth);
		log.info("factoryHeight            = {}", factoryHeight);
		log.info("realWidthM               = {}", realWidthM);
		log.info("realHeightM              = {}", realHeightM);
		log.info("marginLeftPx             = {}", marginLeftPx);
		log.info("marginTopPx              = {}", marginTopPx);
		log.info("dbYIsBottomLeft          = {}", dbYIsBottomLeft);
		log.info("forkliftStartX           = {}", forkliftStartX);
		log.info("forkliftStartY           = {}", forkliftStartY);
		log.info("gridCell                 = {}", gridCell);
		log.info("maskBlockedIfDarkerThan  = {}", maskBlockedIfDarkerThan);
		log.info("maskBlurRadius           = {}", maskBlurRadius);
		log.info("obstacleDilateCells      = {}", obstacleDilateCells);
		log.info("allowDiagonal            = {}", allowDiagonal);

		if (influx != null) {
			log.info("influx.url               = {}", influx.url);
			log.info("influx.org               = {}", influx.org);
			log.info("influx.bucket            = {}", influx.bucket);
			log.info("influx.measurement       = {}", influx.measurement);
			// token은 로그에 남기지 않는게 안전합니다.
			log.info("influx.token             = {}", (influx.token == null || influx.token.isBlank()) ? "(empty)" : "(set)");
		} else {
			log.info("influx                   = null");
		}

		log.info("====================================");
	}

	// getters/setters
	public String getBackgroundImage() { return backgroundImage; }
	public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }

	public String getObstacleMaskImage() { return obstacleMaskImage; }
	public void setObstacleMaskImage(String obstacleMaskImage) { this.obstacleMaskImage = obstacleMaskImage; }

	public int getFactoryWidth() { return factoryWidth; }
	public void setFactoryWidth(int factoryWidth) { this.factoryWidth = factoryWidth; }

	public int getFactoryHeight() { return factoryHeight; }
	public void setFactoryHeight(int factoryHeight) { this.factoryHeight = factoryHeight; }

	public double getRealWidthM() { return realWidthM; }
	public void setRealWidthM(double realWidthM) { this.realWidthM = realWidthM; }

	public double getRealHeightM() { return realHeightM; }
	public void setRealHeightM(double realHeightM) { this.realHeightM = realHeightM; }

	public int getMarginLeftPx() { return marginLeftPx; }
	public void setMarginLeftPx(int marginLeftPx) { this.marginLeftPx = marginLeftPx; }

	public int getMarginTopPx() { return marginTopPx; }
	public void setMarginTopPx(int marginTopPx) { this.marginTopPx = marginTopPx; }

	public boolean isDbYIsBottomLeft() { return dbYIsBottomLeft; }
	public void setDbYIsBottomLeft(boolean dbYIsBottomLeft) { this.dbYIsBottomLeft = dbYIsBottomLeft; }

	public int getForkliftStartX() { return forkliftStartX; }
	public void setForkliftStartX(int forkliftStartX) { this.forkliftStartX = forkliftStartX; }

	public int getForkliftStartY() { return forkliftStartY; }
	public void setForkliftStartY(int forkliftStartY) { this.forkliftStartY = forkliftStartY; }

	public int getGridCell() { return gridCell; }
	public void setGridCell(int gridCell) { this.gridCell = gridCell; }

	public int getMaskBlockedIfDarkerThan() { return maskBlockedIfDarkerThan; }
	public void setMaskBlockedIfDarkerThan(int maskBlockedIfDarkerThan) { this.maskBlockedIfDarkerThan = maskBlockedIfDarkerThan; }

	public double getMaskBlurRadius() { return maskBlurRadius; }
	public void setMaskBlurRadius(double maskBlurRadius) { this.maskBlurRadius = maskBlurRadius; }

	public int getObstacleDilateCells() { return obstacleDilateCells; }
	public void setObstacleDilateCells(int obstacleDilateCells) { this.obstacleDilateCells = obstacleDilateCells; }

	public boolean isAllowDiagonal() { return allowDiagonal; }
	public void setAllowDiagonal(boolean allowDiagonal) { this.allowDiagonal = allowDiagonal; }

	// AppProps 안에 있는 AppMap 클래스에 추가
	private String rangeStart = "-6h";
	private String aggEvery = "1s";
	private Integer autoRefreshMs = 1000;

	public String getRangeStart() { return rangeStart; }
	public void setRangeStart(String rangeStart) { this.rangeStart = rangeStart; }

	public String getAggEvery() { return aggEvery; }
	public void setAggEvery(String aggEvery) { this.aggEvery = aggEvery; }

	public Integer getAutoRefreshMs() { return autoRefreshMs; }
	public void setAutoRefreshMs(Integer autoRefreshMs) { this.autoRefreshMs = autoRefreshMs; }


}
