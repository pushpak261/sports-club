import React from "react";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import InventoryEditor from "./InventoryEditor";
import ApiService from "../../service/ApiService";

jest.mock("../../service/ApiService", () => ({
    __esModule: true,
    default: { getStock: jest.fn(), setStock: jest.fn() }
}));

test("loads current inventory and submits a confirmed adjustment", async () => {
    ApiService.getStock.mockResolvedValue({ available: 4 });
    ApiService.setStock.mockResolvedValue({ available: 7 });
    const confirm = jest.spyOn(window, "confirm").mockReturnValue(true);
    try {
        render(<InventoryEditor productId={3} />);
        const input = await screen.findByDisplayValue("4");
        fireEvent.change(input, { target: { value: "7" } });
        fireEvent.click(screen.getByRole("button", { name: "Set stock" }));
        await waitFor(() => expect(ApiService.setStock).toHaveBeenCalledWith(3, 7));
        expect(await screen.findByText("Inventory saved")).toBeInTheDocument();
    } finally {
        confirm.mockRestore();
    }
});
