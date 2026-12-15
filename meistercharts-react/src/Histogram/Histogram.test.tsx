/**
 * Imports
 */

import * as meistercharts from "@meistercharts/meistercharts";
import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { Histogram, type HistogramConfiguration } from "./Histogram";

/**
 * Mock meistercharts api
 */

const setData = vi.fn();
const setStyle = vi.fn();
const dispose = vi.fn();

vi.mock("@meistercharts/meistercharts", () => ({
  createHistogram: vi.fn(() => ({
    setData,
    setStyle,
    holder: window.document.createElement("div"),
    dispose,
  })),
}));

/**
 * base config for histogram
 */

const config: HistogramConfiguration = {
  data: {
    categories: [
      { label: "Monday", values: [2] },
      { label: "Tuesday", values: [30] },
      { label: "Wednesday", values: [20] },
      { label: "Thursday", values: [25] },
      { label: "Friday", values: [20] },
      { label: "Saturday", values: [35] },
      { label: "Sunday", values: [45] },
    ],
  },
};

/**
 * Tests for the Histogram component
 */

describe("Histogram", () => {
  it("should call the meistercharts api to render the histogram", () => {
    render(<Histogram configuration={config} />);

    expect(meistercharts.createHistogram).toHaveBeenCalledOnce();
    expect(setData).toHaveBeenCalledWith(config.data);
    expect(setStyle).toHaveBeenCalledWith(config.style ?? {});
  });
});
