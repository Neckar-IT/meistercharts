/**
 * Imports
 */

import * as meistercharts from "@meistercharts/meistercharts";
import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { LineChartSimple, type LineChartSimpleConfiguration } from "./LineChartSimple";

/**
 * Mock meistercharts api
 */

const setData = vi.fn();
const setStyle = vi.fn();
const dispose = vi.fn();

vi.mock("@meistercharts/meistercharts", () => ({
  createLineChartSimple: vi.fn(() => ({
    setData,
    setStyle,
    holder: window.document.createElement("div"),
    dispose,
  })),
}));

/**
 * base config for the line chart
 */

const config: LineChartSimpleConfiguration = {
  data: {
    categories: [
      { label: "Monday", values: [2, 20, 30, 40] },
      { label: "Tuesday", values: [30, 32, 15, 50] },
      { label: "Wednesday", values: [20, 25, 35, 50] },
      { label: "Thursday", values: [20, 25, 35, 50] },
      { label: "Friday", values: [20, 25, 12, 40] },
      { label: "Saturday", values: [84, 1, 64, 40] },
      { label: "Sunday", values: [20, 25, 12, 40] },
    ],
  },
};

/**
 * Tests for the LineChartSimple component
 */

describe("LineChartSimple", () => {
  it("should call the meistercharts api to render the line chart", () => {
    render(<LineChartSimple configuration={config} />);

    expect(meistercharts.createLineChartSimple).toHaveBeenCalledOnce();
    expect(setData).toHaveBeenCalledWith(config.data);
    expect(setStyle).toHaveBeenCalledWith(config.style ?? {});
  });
});
