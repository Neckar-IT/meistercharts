/**
 * Imports
 */

import * as meistercharts from "@meistercharts/meistercharts";
import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { Compass, type CompassConfiguration } from "./Compass";

/**
 * Mock meistercharts api
 */

const setData = vi.fn();
const setStyle = vi.fn();
const dispose = vi.fn();

vi.mock("@meistercharts/meistercharts", () => ({
  createCompass: vi.fn(() => ({
    setData,
    setStyle,
    holder: window.document.createElement("div"),
    dispose,
  })),
}));

/**
 * base config for compass
 */

const compassConfig: CompassConfiguration = {
  data: {
    currentValue: 50,
  },
};

/**
 * Tests for the Compass component
 */

describe("Compass", () => {
  it("should call the meistercharts api to render the compass", () => {
    render(<Compass configuration={compassConfig} />);

    expect(meistercharts.createCompass).toHaveBeenCalledOnce();
    expect(setData).toHaveBeenCalledWith(compassConfig.data);
    expect(setStyle).toHaveBeenCalledWith(compassConfig.style ?? {});
  });
});
