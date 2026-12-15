/**
 * Imports
 */

import * as meistercharts from "@meistercharts/meistercharts";
import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { BarChartStacked, type BarChartStackedConfiguration } from "./BarChartStacked";

/**
 * Mock meistercharts api
 */

const setData = vi.fn();
const setStyle = vi.fn();
const dispose = vi.fn();

vi.mock("@meistercharts/meistercharts", () => ({
  createBarChartStacked: vi.fn(() => ({
    setData,
    setStyle,
    holder: window.document.createElement("div"),
    dispose,
  })),
}));

/**
 * base config for bar chart
 */

const config: BarChartStackedConfiguration = {
  data: {
    categories: [
      { label: "Monday", values: [2, 20, 30, 40] },
      { label: "Tuesday", values: [30, 32, 15, 50] },
      { label: "Wednesday", values: [20, 25, 35, 50] },
      { label: "Thursday", values: [20, 25, 35, 50] },
      { label: "Friday", values: [20, 25, 12, 40] },
    ],
  },
};

/**
 * Tests for the BarChartStacked component
 */

describe("BarChartStacked", () => {
  it("should call the meistercharts api to render the stacked bar chart", () => {
    render(<BarChartStacked configuration={config} />);

    expect(meistercharts.createBarChartStacked).toHaveBeenCalledOnce();
    expect(setData).toHaveBeenCalledWith(config.data);
    expect(setStyle).toHaveBeenCalledWith(config.style ?? {});
  });
});
